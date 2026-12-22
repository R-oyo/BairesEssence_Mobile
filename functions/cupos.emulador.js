// Prueba de liberarLugares y finalizarViajes contra el emulador de Firestore.
// Correr con: cd functions && npm run test:emulador   (necesita Java)
const { test, after } = require("node:test");
const assert = require("node:assert");
const admin = require("firebase-admin");
const { liberarLugares } = require("./cupos");
const { finalizarViajes } = require("./finalizar");

const app = admin.initializeApp({ projectId: "demo-baires" }, "cupos");
const db = app.firestore();
const DIA = "2026-12-28";
const cupo = (id, fecha = DIA) => db.doc(`servicios/${id}/cupos/${fecha}`);
const ocupados = async (id, fecha) => (await cupo(id, fecha).get()).get("ocupados");

after(() => app.delete());

const reserva = (estado, id, personas, fecha = DIA) => ({ estado, servicios: [{ id, personas, fecha }] });
const evento = (n) => `ev-${n}-${Date.now()}`;

test("al cancelar se liberan los lugares, y el mismo evento repetido no libera de nuevo", async () => {
  await cupo("c1").set({ ocupados: 7 });
  const id = evento("a");
  await liberarLugares(db, id, reserva("pendiente", "c1", 3), reserva("cancelada", "c1", 3));
  await liberarLugares(db, id, reserva("pendiente", "c1", 3), reserva("cancelada", "c1", 3));
  assert.strictEqual(await ocupados("c1"), 4);
});

test("cambiar de día libera solo el anterior y nunca baja de cero", async () => {
  await cupo("c2").set({ ocupados: 1 });
  await cupo("c2", "2026-12-30").set({ ocupados: 5 });
  await liberarLugares(db, evento("b"), reserva("pendiente", "c2", 2), reserva("pendiente", "c2", 2, "2026-12-30"));
  assert.strictEqual(await ocupados("c2"), 0);
  assert.strictEqual(await ocupados("c2", "2026-12-30"), 5);
});

test("un servicio sin límite no crea contadores", async () => {
  await liberarLugares(db, evento("c"), reserva("pendiente", "c3", 2), reserva("cancelada", "c3", 2));
  assert.strictEqual((await cupo("c3").get()).exists, false);
});

test("finaliza las pagadas de viajes terminados y deja el resto como está", async () => {
  const guardar = (id, estado, checkout) => db.doc(`reservas/${id}`).set({ estado, checkout });
  await Promise.all([
    guardar("f1", "pagada", "2026-12-20"), guardar("f2", "pagada", "2026-12-21"),
    guardar("f3", "confirmada", "2026-12-20"), guardar("f4", "cancelada", "2026-12-20"),
  ]);
  assert.strictEqual(await finalizarViajes(db, "2026-12-21"), 1);
  const estado = async (id) => (await db.doc(`reservas/${id}`).get()).get("estado");
  assert.deepStrictEqual(await Promise.all(["f1", "f2", "f3", "f4"].map(estado)), ["finalizada", "pagada", "confirmada", "cancelada"]);
});
