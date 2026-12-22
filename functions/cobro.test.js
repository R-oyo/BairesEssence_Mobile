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

test("el paquete completo se cobra con descuento; si falta una actividad, no", () => {
  const precios = { a: "7500", b: 9995, c: 100 };
  const paquete = { id: "p", descuento: 10, servicios: ["a", "b"] };
  const servicio = (id, personas = 1) => ({ id, personas });
  assert.strictEqual(calcularCobro([servicio("a", 2), servicio("b"), servicio("c")], precios, paquete).total, 6750 * 2 + 8996 + 100);
  assert.strictEqual(calcularCobro([servicio("a", 2), servicio("c")], precios, paquete).total, 15100);
  for (const descuento of [100, 250, -5, "x"]) {
    assert.strictEqual(calcularCobro([servicio("a"), servicio("b")], precios, { ...paquete, descuento }).total, 17495);
  }
});
