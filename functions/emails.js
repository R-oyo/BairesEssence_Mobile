// Emails de reservas, en el idioma del turista ("reserva.idioma": "es" o "en").
// El aviso al seller y al admin va siempre en español, como sus paneles.

const TEXTOS = {
  es: {
    hola: (n) => (n ? `Hola, ${n}:` : "Hola:"),
    fechas: "Fechas del viaje", personas: (n) => `${n} ${n === 1 ? "persona" : "personas"}`,
    recibidaAsunto: "Recibimos tu reserva",
    recibida: "Recibimos tu reserva. Entrá a Mis Reservas, completá tus datos y confirmá tu parte para que el guía la apruebe.",
    confirmadaAsunto: "Tu reserva está confirmada",
    confirmada: "El guía confirmó tu reserva. Ya podés pagarla desde Mis Reservas.",
    canceladaAsunto: "Tu reserva se canceló",
    cancelada: "Tu reserva se canceló.",
    motivo: "Motivo",
  },
  en: {
    hola: (n) => (n ? `Hi ${n},` : "Hi,"),
    fechas: "Travel dates", personas: (n) => `${n} ${n === 1 ? "person" : "people"}`,
    recibidaAsunto: "We got your booking",
    recibida: "We got your booking. Go to My Bookings, fill in your details and confirm your part so the guide can approve it.",
    confirmadaAsunto: "Your booking is confirmed",
    confirmada: "The guide confirmed your booking. You can now pay for it in My Bookings.",
    canceladaAsunto: "Your booking was cancelled",
    cancelada: "Your booking was cancelled.",
    motivo: "Reason",
  },
};

const idiomaDe = (reserva) => (String(reserva?.idioma || "").startsWith("en") ? "en" : "es");

function fechaLegible(iso, idioma) {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(iso || "")) return iso || "";
  return new Intl.DateTimeFormat(idioma === "en" ? "en-US" : "es-AR", { day: "numeric", month: "long", timeZone: "UTC" })
    .format(new Date(`${iso}T00:00:00Z`));
}

const escapar = (s) => String(s).replace(/[&<>"]/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;" })[c]);

// Una línea por experiencia: "Tour: 2 personas, 28 de diciembre, 21:00"
const lineasDeServicios = (reserva, idioma) => (reserva.servicios || []).filter((s) => s?.title).map((s) =>
  `${s.title}: ${[TEXTOS[idioma].personas(Number(s.personas) || 1), fechaLegible(s.fecha, idioma), s.horario].filter(Boolean).join(", ")}`);

function armar(para, asunto, parrafos, lineas) {
  return {
    to: para,
    subject: asunto.replace(/[\r\n]+/g, " "),
    text: [...parrafos, lineas.map((l) => `- ${l}`).join("\n"), "Baires Essence"].filter(Boolean).join("\n\n"),
    html: `<div style="font-family:Arial,sans-serif;font-size:16px;line-height:1.5;color:#1c1917;max-width:560px">
<p style="background:#152C1E;color:#FDC43F;font-size:20px;font-weight:bold;padding:16px 20px;margin:0 0 20px">Baires Essence</p>
${parrafos.map((p) => `<p>${escapar(p)}</p>`).join("\n")}
${lineas.length ? `<ul>${lineas.map((l) => `<li>${escapar(l)}</li>`).join("")}</ul>` : ""}
</div>`,
  };
}

const rango = (r, idioma) => [r.checkin, r.checkout].filter(Boolean).map((f) => fechaLegible(f, idioma)).join(" – ");

// Al turista, cuando reserva
function emailRecibida(reserva) {
  if (!reserva?.email) return null;
  const idioma = idiomaDe(reserva);
  const t = TEXTOS[idioma];
  return armar(reserva.email, t.recibidaAsunto,
    [t.hola(reserva.fullname), t.recibida, `${t.fechas}: ${rango(reserva, idioma)}`], lineasDeServicios(reserva, idioma));
}

// Al turista, cuando otro confirma o cancela su reserva. null si no hay que avisar.
function emailDeEstado(antes, despues) {
  if (!antes || !despues || antes.estado === despues.estado || !despues.email) return null;
  if (!["confirmada", "cancelada"].includes(despues.estado)) return null;
  if (despues.motivoCancelacion === "Cancelada por el usuario") return null;
  const idioma = idiomaDe(despues);
  const t = TEXTOS[idioma];
  return armar(despues.email, t[`${despues.estado}Asunto`],
    [t.hola(despues.fullname), t[despues.estado],
      ...(despues.estado === "cancelada" && despues.motivoCancelacion ? [`${t.motivo}: ${despues.motivoCancelacion}`] : []),
      `${t.fechas}: ${rango(despues, idioma)}`],
    lineasDeServicios(despues, idioma));
}

// A las empresas de las experiencias y al admin (RF-03, CP10). Sin repetidos ni vacíos.
function emailsDeAviso(reserva, empresas, adminEmail) {
  const para = new Set([...empresas.map((e) => e?.email), adminEmail]
    .map((e) => (typeof e === "string" ? e.trim().toLowerCase() : ""))
    .filter((e) => e.includes("@")));
  return [...para].map((email) => armar(email, `Nueva reserva de ${reserva.fullname || reserva.email || "un turista"}`,
    [`${reserva.fullname || "Un turista"} (${reserva.email || "sin email"}) hizo una reserva.`,
      `Fechas del viaje: ${rango(reserva, "es")}`,
      ...(reserva.comentario ? [`Comentario: ${reserva.comentario}`] : [])],
    lineasDeServicios(reserva, "es")));
}

module.exports = { emailRecibida, emailDeEstado, emailsDeAviso };
