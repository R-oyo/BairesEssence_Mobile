// Prueba de ajustarCupos contra el emulador de Firestore.
// Correr con: cd functions && npm run test:emulador   (necesita Java)
const { test, after } = require("node:test");
const assert = require("node:assert");
const admin = require("firebase-admin");
const { ajustarCupos } = require("./cupos");

const app = admin.initializeApp({ projectId: "demo-baires" }, "cupos");
const db = app.firestore();
const servicio = (id) => db.collection("servicios").doc(id);
const cupo = async (id) => (await servicio(id).get()).get("cupoActual");

after(() => app.delete());

const pendiente = (id, personas) => ({ estado: "pendiente", servicios: [{ id, personas }] });
const cancelada = (id, personas) => ({ estado: "cancelada", servicios: [{ id, personas }] });
const evento = (n) => `ev-${n}-${Date.now()}`;

test("al cancelar vuelve el cupo, y el mismo evento repetido no suma de nuevo", async () => {
  await servicio("c1").set({ cupoMaximo: 10, cupoActual: 7 });
  const id = evento("a");
  await ajustarCupos(db, id, pendiente("c1", 3), cancelada("c1", 3));
  await ajustarCupos(db, id, pendiente("c1", 3), cancelada("c1", 3));
  assert.strictEqual(await cupo("c1"), 10);
});

test("nunca pasa del máximo ni baja de cero", async () => {
  await servicio("c2").set({ cupoMaximo: 10, cupoActual: 9 });
  await ajustarCupos(db, evento("b"), pendiente("c2", 5), undefined);
  assert.strictEqual(await cupo("c2"), 10);
  await ajustarCupos(db, evento("c"), pendiente("c2", 1), pendiente("c2", 50));
  assert.strictEqual(await cupo("c2"), 0);
});

test("una reserva nueva o un servicio sin límite no cambian nada", async () => {
  await servicio("c3").set({ cupoMaximo: 10, cupoActual: 8 });
  await servicio("c4").set({ title: "sin cupo" });
  await ajustarCupos(db, evento("d"), undefined, pendiente("c3", 2));
  await ajustarCupos(db, evento("e"), pendiente("c4", 2), cancelada("c4", 2));
  assert.strictEqual(await cupo("c3"), 8);
  assert.strictEqual(await cupo("c4"), undefined);
});
