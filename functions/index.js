const { onRequest } = require("firebase-functions/v2/https");
const { onDocumentCreated, onDocumentUpdated, onDocumentWritten } = require("firebase-functions/v2/firestore");
const { defineSecret, defineString } = require("firebase-functions/params");
const admin = require("firebase-admin");
const express = require("express");
const axios = require("axios");
const { calcularCobro } = require("./cobro");
const { marcarPagada: marcarPagadaEn } = require("./pagada");
const { ajustarCupos } = require("./cupos");
const { destinatariosAviso, avisoDeEstado } = require("./avisos");

// En Cloud Functions las credenciales de Admin salen del service account
// del entorno (Application Default Credentials); no hace falta cargar un JSON.
admin.initializeApp();
const db = admin.firestore();

// ── Secrets (Google Secret Manager). Se cargan con:
//    firebase functions:secrets:set MP_ACCESS_TOKEN   (idem PAYPAL_*)
const MP_ACCESS_TOKEN = defineSecret("MP_ACCESS_TOKEN");
const PAYPAL_CLIENT_ID = defineSecret("PAYPAL_CLIENT_ID");
const PAYPAL_CLIENT_SECRET = defineSecret("PAYPAL_CLIENT_SECRET");
// Opcional: solo hace falta si la cuenta de EmailJS tiene "API calls" en
// modo estricto (ver nota en onReservaCreada más abajo).
const EMAILJS_PRIVATE_KEY = defineSecret("EMAILJS_PRIVATE_KEY");

// ── Config no sensible (parámetros con default; se pueden fijar en deploy).
const PAYPAL_SANDBOX = defineString("PAYPAL_SANDBOX", { default: "true" });
const APP_DOMAIN = defineString("APP_DOMAIN", { default: "https://www.mercadopago.com.ar" });
const MP_WEBHOOK_URL = defineString("MP_WEBHOOK_URL", {
  default: "https://baires-essence.web.app/webhook/mercadopago",
});
// ID del webhook que da el dashboard de PayPal al registrarlo. Vacío ->
// /paypalWebhook rechaza todo, porque sin él no se puede verificar la firma.
const PAYPAL_WEBHOOK_ID = defineString("PAYPAL_WEBHOOK_ID", { default: "" });
// URL pública de la API (Hosting); PayPal vuelve a ${API_BASE_URL}/paypalReturn.
const API_BASE_URL = defineString("API_BASE_URL", { default: "https://baires-essence.web.app" });

// EmailJS: vacíos por defecto -> onReservaCreada no manda nada hasta que
// se configuren (ver README.md).
const EMAILJS_SERVICE_ID = defineString("EMAILJS_SERVICE_ID", { default: "" });
const EMAILJS_TEMPLATE_ID = defineString("EMAILJS_TEMPLATE_ID", { default: "" });
const EMAILJS_PUBLIC_KEY = defineString("EMAILJS_PUBLIC_KEY", { default: "" });
// Template del aviso al seller y al admin; vacío -> no se manda el aviso.
const EMAILJS_TEMPLATE_AVISO_ID = defineString("EMAILJS_TEMPLATE_AVISO_ID", { default: "" });
const ADMIN_EMAIL = defineString("ADMIN_EMAIL", { default: "" });
// Template que avisa al turista que su reserva se confirmó o se canceló.
const EMAILJS_TEMPLATE_ESTADO_ID = defineString("EMAILJS_TEMPLATE_ESTADO_ID", { default: "" });

const app = express();
app.use(express.json());

// ── Middleware: verifica el ID token de Firebase en el header Authorization
async function verifyFirebaseToken(req, res, next) {
  const auth = req.headers.authorization;
  if (!auth?.startsWith("Bearer ")) {
    return res.status(401).json({ error: "Token requerido." });
  }
  try {
    const decoded = await admin.auth().verifyIdToken(auth.split("Bearer ")[1]);
    req.uid = decoded.uid;
    next();
  } catch {
    res.status(401).json({ error: "Token inválido." });
  }
}

// Carga la reserva y arma el cobro. Solo el dueño puede pagarla y solo si
// el seller ya la confirmó; los precios salen de "servicios" (ver cobro.js).
// Devuelve { error, status } si no se puede cobrar.
async function cobroDeReserva(reservaId, uid) {
  if (typeof reservaId !== "string" || !reservaId) {
    return { status: 400, error: "reservaId requerido." };
  }
  const snap = await db.collection("reservas").doc(reservaId).get();
  if (!snap.exists) return { status: 404, error: "Reserva no encontrada." };

  const reserva = snap.data();
  if (reserva.userId !== uid) return { status: 403, error: "La reserva no es tuya." };
  if (reserva.estado !== "confirmada") {
    return { status: 409, error: "La reserva todavía no está lista para pagar." };
  }

  const servicios = Array.isArray(reserva.servicios) ? reserva.servicios : [];
  const ids = [...new Set(servicios.map((s) => s?.id).filter((id) => typeof id === "string" && id))];
  const docs = ids.length ? await db.getAll(...ids.map((id) => db.collection("servicios").doc(id))) : [];
  const precios = Object.fromEntries(docs.filter((d) => d.exists).map((d) => [d.id, d.get("price")]));

  try {
    return calcularCobro(servicios, precios);
  } catch (err) {
    return { status: 409, error: err.message };
  }
}

// ── POST /createMercadoPagoPreference
// Body: { reservaId: string }
// Header: Authorization: Bearer <firebase_id_token>
app.post("/createMercadoPagoPreference", verifyFirebaseToken, async (req, res) => {
  const { reservaId } = req.body;
  let cobro;
  try {
    cobro = await cobroDeReserva(reservaId, req.uid);
  } catch (err) {
    console.error("Error leyendo la reserva:", err.message);
    return res.status(500).json({ error: "Error al crear preferencia de pago." });
  }
  if (cobro.error) return res.status(cobro.status).json({ error: cobro.error });
  const { items } = cobro;

  const appDomain = APP_DOMAIN.value();
  const webhookUrl = MP_WEBHOOK_URL.value();

  const preference = {
    items,
    external_reference: reservaId,
    back_urls: {
      success: `${appDomain}/pago/success`,
      failure: `${appDomain}/pago/failure`,
      pending: `${appDomain}/pago/pending`,
    },
    auto_return: "approved",
    ...(webhookUrl && { notification_url: webhookUrl }),
  };

  try {
    const mpRes = await axios.post(
      "https://api.mercadopago.com/checkout/preferences",
      preference,
      { headers: { Authorization: `Bearer ${MP_ACCESS_TOKEN.value()}` } }
    );
    res.json({ preferenceId: mpRes.data.id, initPoint: mpRes.data.init_point });
  } catch (err) {
    console.error("MP API error:", err.response?.data || err.message);
    res.status(500).json({ error: "Error al crear preferencia de pago." });
  }
});

const marcarPagada = (reservaId, datosPago) => marcarPagadaEn(db, reservaId, datosPago);

// ── POST /webhook/mercadopago
// Recibe notificaciones IPN de MercadoPago y marca la reserva pagada.
// Solo actúa con pagos "approved": un intento rechazado o en proceso no
// cambia el estado (el turista puede reintentar).
app.post("/webhook/mercadopago", async (req, res) => {
  const { type, data } = req.body;
  if (type !== "payment" || !data?.id) {
    return res.status(200).send("OK");
  }

  try {
    const payRes = await axios.get(
      `https://api.mercadopago.com/v1/payments/${encodeURIComponent(data.id)}`,
      { headers: { Authorization: `Bearer ${MP_ACCESS_TOKEN.value()}` } }
    );
    const { status: mpStatus, external_reference: reservaId, transaction_amount: monto } = payRes.data;
    if (reservaId && mpStatus === "approved") {
      await marcarPagada(reservaId, {
        pagoId: String(data.id), metodoPago: "mercadopago", montoPagado: Number(monto), mpStatus,
      });
    }
  } catch (err) {
    // 500 para que Mercado Pago reintente: si no, el pago se pierde
    console.error("Webhook error:", err.response?.data || err.message);
    return res.status(500).send("Error");
  }

  res.status(200).send("OK");
});

// ── POST /createPaypalOrder
// Body: { reservaId: string }
// Header: Authorization: Bearer <firebase_id_token>
const paypalBase = () => PAYPAL_SANDBOX.value() === "false"
  ? "https://api-m.paypal.com"
  : "https://api-m.sandbox.paypal.com";

async function paypalAccessToken() {
  const tokenRes = await axios.post(
    `${paypalBase()}/v1/oauth2/token`,
    "grant_type=client_credentials",
    {
      auth: { username: PAYPAL_CLIENT_ID.value(), password: PAYPAL_CLIENT_SECRET.value() },
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
    }
  );
  return tokenRes.data.access_token;
}

app.post("/createPaypalOrder", verifyFirebaseToken, async (req, res) => {
  const { reservaId } = req.body;
  let cobro;
  try {
    cobro = await cobroDeReserva(reservaId, req.uid);
  } catch (err) {
    console.error("Error leyendo la reserva:", err.message);
    return res.status(500).json({ error: "Error al crear orden de pago con PayPal." });
  }
  if (cobro.error) return res.status(cobro.status).json({ error: cobro.error });
  const { total } = cobro;

  try {
    // 1. Obtener access token
    const accessToken = await paypalAccessToken();

    // 2. Crear orden — monto en USD
    // shortcut: cotización fija de 1000 ARS por USD, cobra mal si el dólar se mueve; leerla de config antes de habilitar PayPal
    const amountUSD = (total / 1000).toFixed(2);
    const apiBase = API_BASE_URL.value();
    const orderRes = await axios.post(
      `${paypalBase()}/v2/checkout/orders`,
      {
        intent: "CAPTURE",
        purchase_units: [
          {
            reference_id: reservaId,
            // custom_id viaja en el evento de captura; reference_id no
            custom_id: reservaId,
            amount: { currency_code: "USD", value: amountUSD },
            description: "Reserva BairesEssence",
          },
        ],
        application_context: {
          user_action: "PAY_NOW",
          // PayPal vuelve acá tras la aprobación y ahí se captura el pago
          return_url: `${apiBase}/paypalReturn`,
          cancel_url: `${apiBase}/paypalReturn?cancelado=1`,
        },
      },
      { headers: { Authorization: `Bearer ${accessToken}`, "Content-Type": "application/json" } }
    );

    const approveUrl = orderRes.data.links.find((l) => l.rel === "approve")?.href;
    if (!approveUrl) throw new Error("No se encontró la URL de aprobación de PayPal.");

    res.json({ approveUrl, orderId: orderRes.data.id });
  } catch (err) {
    console.error("PayPal API error:", err.response?.data || err.message);
    res.status(500).json({ error: "Error al crear orden de pago con PayPal." });
  }
});

// ── POST /paypalWebhook
// Pregunta a PayPal si el evento lo mandó PayPal (firma de los headers
// paypal-*). Sin esto, cualquiera marca una reserva "pagada" con un curl.
async function webhookPaypalEsValido(req) {
  const webhookId = PAYPAL_WEBHOOK_ID.value();
  if (!webhookId || !req.rawBody) return false;
  const h = req.headers;
  const meta = JSON.stringify({
    auth_algo: h["paypal-auth-algo"],
    cert_url: h["paypal-cert-url"],
    transmission_id: h["paypal-transmission-id"],
    transmission_sig: h["paypal-transmission-sig"],
    transmission_time: h["paypal-transmission-time"],
    webhook_id: webhookId,
  });
  // El evento va tal cual llegó: re-serializar el JSON puede romper la firma.
  const body = `${meta.slice(0, -1)},"webhook_event":${req.rawBody.toString("utf8")}}`;
  const verifRes = await axios.post(
    `${paypalBase()}/v1/notifications/verify-webhook-signature`,
    body,
    { headers: { Authorization: `Bearer ${await paypalAccessToken()}`, "Content-Type": "application/json" } }
  );
  return verifRes.data.verification_status === "SUCCESS";
}

// Recibe evento PAYMENT.CAPTURE.COMPLETED y actualiza estado de reserva
app.post("/paypalWebhook", async (req, res) => {
  try {
    if (!(await webhookPaypalEsValido(req))) return res.status(400).send("Firma inválida.");
  } catch (err) {
    // 500 para que PayPal reintente si la verificación falló de nuestro lado
    console.error("PayPal verify error:", err.response?.data || err.message);
    return res.status(500).send("Error verificando el evento.");
  }

  // Respaldo de /paypalReturn: si el turista cerró la pestaña antes de volver,
  // el pago igual se registra cuando PayPal avisa la captura.
  const { event_type, resource } = req.body;
  const reservaId = resource?.custom_id;
  if (event_type === "PAYMENT.CAPTURE.COMPLETED" && reservaId) {
    try {
      await marcarPagada(reservaId, {
        pagoId: resource.id ?? null, metodoPago: "paypal", montoPagado: Number(resource.amount?.value) || null,
      });
    } catch (err) {
      console.error("PayPal webhook error:", err.message);
      return res.status(500).send("Error");
    }
  }
  res.status(200).send("OK");
});

const paginaRetorno = (titulo, texto) => `<!DOCTYPE html>
<html lang="es"><head><meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>${titulo}</title></head>
<body style="font-family: sans-serif; text-align: center; padding: 48px 24px;">
<h1>${titulo}</h1><p>${texto}</p></body></html>`;

// ── GET /paypalReturn?token=<orderId>
// PayPal redirige acá al turista después de aprobar el pago. Sin este
// capture la orden queda aprobada pero el dinero nunca se cobra.
app.get("/paypalReturn", async (req, res) => {
  const orderId = req.query.token;
  if (req.query.cancelado || typeof orderId !== "string" || !orderId) {
    return res.send(paginaRetorno("Pago cancelado", "No se hizo ningún cobro. Podés volver a la app."));
  }

  try {
    const capRes = await axios.post(
      `${paypalBase()}/v2/checkout/orders/${encodeURIComponent(orderId)}/capture`,
      {},
      { headers: { Authorization: `Bearer ${await paypalAccessToken()}`, "Content-Type": "application/json" } }
    );
    const unidad = capRes.data.purchase_units?.[0];
    const captura = unidad?.payments?.captures?.[0];
    if (capRes.data.status === "COMPLETED" && unidad?.reference_id) {
      await marcarPagada(unidad.reference_id, {
        pagoId: captura?.id ?? null, metodoPago: "paypal",
        montoPagado: Number(captura?.amount?.value) || null, paypalOrderId: orderId,
      });
    }
  } catch (err) {
    // ORDER_ALREADY_CAPTURED: el turista recargó la página; el pago ya está registrado
    const yaCapturada = err.response?.data?.details?.some((d) => d.issue === "ORDER_ALREADY_CAPTURED");
    if (!yaCapturada) {
      console.error("PayPal capture error:", err.response?.data || err.message);
      return res.status(500).send(paginaRetorno("No se pudo completar el pago",
        "No se cobró nada. Volvé a la app e intentá de nuevo."));
    }
  }
  res.send(paginaRetorno("Pago recibido", "Ya podés volver a la app: la reserva se actualiza sola."));
});

// Exporta el Express app como una única Cloud Function HTTP (2ª gen).
exports.api = onRequest(
  {
    region: "us-central1",
    secrets: [MP_ACCESS_TOKEN, PAYPAL_CLIENT_ID, PAYPAL_CLIENT_SECRET],
  },
  app
);

// Manda un email con EmailJS. "variables" son las del template.
async function enviarEmail(templateId, variables) {
  const privateKey = EMAILJS_PRIVATE_KEY.value();
  await axios.post("https://api.emailjs.com/api/v1.0/email/send", {
    service_id: EMAILJS_SERVICE_ID.value(),
    template_id: templateId,
    user_id: EMAILJS_PUBLIC_KEY.value(),
    ...(privateKey && { accessToken: privateKey }),
    template_params: variables,
  });
}

// ── Emails de una reserva nueva (RF-03, CP10) — dispara con cualquier
// reserva, sin importar si la creó la web o el móvil: confirmación al turista
// y aviso a las empresas de las experiencias y al admin. Si faltan los
// parámetros EMAILJS_* no manda nada: es seguro desplegarlo sin configurar.
//
// Se configura en functions/.env (ver README.md). Los dos templates reciben
// "email" (destinatario), fullname, checkin, checkout y servicios (títulos
// separados por coma); el de aviso suma emailTurista, personas y comentario.
exports.onReservaCreada = onDocumentCreated(
  { document: "reservas/{reservaId}", region: "us-central1", secrets: [EMAILJS_PRIVATE_KEY] },
  async (event) => {
    if (!EMAILJS_SERVICE_ID.value() || !EMAILJS_PUBLIC_KEY.value()) {
      console.log("EmailJS no configurado — se omiten los emails de la reserva.");
      return;
    }
    const reserva = event.data?.data();
    if (!reserva) return;
    const { reservaId } = event.params;

    const variables = {
      fullname: reserva.fullname || "",
      checkin: reserva.checkin || "",
      checkout: reserva.checkout || "",
      servicios: (reserva.servicios || []).map((s) => s.title).filter(Boolean).join(", "),
    };

    const envios = [];
    if (EMAILJS_TEMPLATE_ID.value() && reserva.email) {
      envios.push(enviarEmail(EMAILJS_TEMPLATE_ID.value(), { ...variables, email: reserva.email }));
    }
    if (EMAILJS_TEMPLATE_AVISO_ID.value()) {
      const ids = Array.isArray(reserva.companyIds) ? reserva.companyIds : [];
      const empresas = ids.length
        ? (await db.getAll(...ids.map((id) => db.collection("companies").doc(id)))).map((d) => d.data())
        : [];
      for (const email of destinatariosAviso(empresas, ADMIN_EMAIL.value())) {
        envios.push(enviarEmail(EMAILJS_TEMPLATE_AVISO_ID.value(), {
          ...variables,
          email,
          emailTurista: reserva.email || "",
          personas: (reserva.servicios || []).reduce((n, s) => n + (Number(s.personas) || 1), 0),
          comentario: reserva.comentario || "",
        }));
      }
    }

    // Que falle uno no frena a los demás
    for (const r of await Promise.allSettled(envios)) {
      if (r.status === "rejected") {
        console.error(`Email de la reserva ${reservaId}:`, r.reason.response?.data || r.reason.message);
      }
    }
  }
);

// ── Aviso al turista cuando el seller o el admin confirman o cancelan su
// reserva (CP11). El template recibe email, fullname, servicios, estado y motivo.
exports.onEstadoCambiado = onDocumentUpdated(
  { document: "reservas/{reservaId}", region: "us-central1", secrets: [EMAILJS_PRIVATE_KEY] },
  async (event) => {
    const aviso = avisoDeEstado(event.data?.before?.data(), event.data?.after?.data());
    if (!aviso || !EMAILJS_SERVICE_ID.value() || !EMAILJS_PUBLIC_KEY.value() || !EMAILJS_TEMPLATE_ESTADO_ID.value()) return;
    try {
      await enviarEmail(EMAILJS_TEMPLATE_ESTADO_ID.value(), aviso);
    } catch (err) {
      console.error(`Aviso de estado de la reserva ${event.params.reservaId}:`, err.response?.data || err.message);
    }
  }
);

// ── Cupos: los devuelve al cancelar o borrar una reserva y los ajusta si
// cambia la cantidad de personas (ver cupos.js).
exports.onReservaCambiada = onDocumentWritten(
  { document: "reservas/{reservaId}", region: "us-central1", retry: true },
  (event) => ajustarCupos(db, event.id, event.data?.before?.data(), event.data?.after?.data())
);
