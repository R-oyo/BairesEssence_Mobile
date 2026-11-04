// Correr con: cd functions && npm test
const { test } = require("node:test");
const assert = require("node:assert");
const { calcularCobro } = require("./cobro");

test("cobra con el precio de servicios, no con el de la reserva", () => {
  const { items, total } = calcularCobro(
    [{ id: "a", title: "Tour", personas: 2, price: 1 }, { id: "b", personas: 1 }],
    { a: 100, b: "50" }
  );
  assert.strictEqual(total, 250);
  assert.strictEqual(items[0].unit_price, 100);
  assert.strictEqual(items[0].quantity, 2);
});

test("rechaza servicio borrado, sin precio o reserva vacía", () => {
  assert.throws(() => calcularCobro([{ id: "x", personas: 1 }], {}));
  assert.throws(() => calcularCobro([{ id: "a", personas: 1 }], { a: 0 }));
  assert.throws(() => calcularCobro([], { a: 100 }));
  assert.throws(() => calcularCobro(undefined, {}));
});

test("rechaza personas 0, negativas o fraccionarias", () => {
  for (const personas of [0, -1, 1.5, "dos", undefined]) {
    assert.throws(() => calcularCobro([{ id: "a", personas }], { a: 100 }));
  }
});
