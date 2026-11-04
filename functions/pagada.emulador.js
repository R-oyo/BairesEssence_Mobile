// Prueba de marcarPagada contra el emulador de Firestore.
// Correr con: cd functions && npm run test:emulador   (necesita Java)
const { test, after } = require("node:test");
const assert = require("node:assert");
const admin = require("firebase-admin");
const { marcarPagada } = require("./pagada");

admin.initializeApp({ projectId: "demo-baires" });
const db = admin.firestore();
const reserva = (id) => db.collection("reservas").doc(id);

after(() => admin.app().delete());

test("una reserva confirmada pasa a pagada", async () => {
  await reserva("r1").set({ estado: "confirmada" });
  await marcarPagada(db, "r1", { mpPaymentId: "1" });
  const d = (await reserva("r1").get()).data();
  assert.strictEqual(d.estado, "pagada");
  assert.strictEqual(d.mpPaymentId, "1");
});

test("un aviso repetido no pisa una reserva ya pagada", async () => {
  await reserva("r2").set({ estado: "pagada", mpPaymentId: "1" });
  await marcarPagada(db, "r2", { mpPaymentId: "2" });
  assert.strictEqual((await reserva("r2").get()).get("mpPaymentId"), "1");
});

test("un pago sobre una reserva cancelada se guarda sin marcarla pagada", async () => {
  await reserva("r3").set({ estado: "cancelada" });
  await marcarPagada(db, "r3", { paypalCaptureId: "c1" });
  const d = (await reserva("r3").get()).data();
  assert.strictEqual(d.estado, "cancelada");
  assert.strictEqual(d.pagoSinAplicar, true);
  assert.strictEqual(d.paypalCaptureId, "c1");
});

test("una reserva que no existe no se crea", async () => {
  await marcarPagada(db, "no-existe", { mpPaymentId: "9" });
  assert.strictEqual((await reserva("no-existe").get()).exists, false);
});
