const { test } = require("node:test");
const assert = require("node:assert");
const { ajusteDeCupos } = require("./cupos");
const { destinatariosAviso, avisoDeEstado } = require("./avisos");

const reserva = (estado, ...servicios) => ({ estado, servicios });

test("cancelar devuelve los lugares de cada servicio", () => {
  const s = [{ id: "a", personas: 2 }, { id: "b" }];
  assert.deepStrictEqual(ajusteDeCupos(reserva("pendiente", ...s), reserva("cancelada", ...s)), { a: 2, b: 1 });
});

test("borrar una cancelada no devuelve dos veces", () => {
  assert.deepStrictEqual(ajusteDeCupos(reserva("cancelada", { id: "a", personas: 2 }), undefined), {});
});

test("cambiar la cantidad o quitar un servicio ajusta la diferencia", () => {
  const antes = reserva("pendiente", { id: "a", personas: 2 }, { id: "b", personas: 1 });
  assert.deepStrictEqual(ajusteDeCupos(antes, reserva("pendiente", { id: "a", personas: 5 })), { a: -3, b: 1 });
});

test("confirmar o pagar no toca el cupo", () => {
  const s = { id: "a", personas: 2 };
  assert.deepStrictEqual(ajusteDeCupos(reserva("confirmada", s), reserva("pagada", s)), {});
});

test("el aviso va a cada empresa y al admin, sin repetidos ni vacíos", () => {
  assert.deepStrictEqual(
    destinatariosAviso([{ email: "Tango@x.com " }, { email: "" }, undefined, { email: "tango@x.com" }], "admin@x.com"),
    ["tango@x.com", "admin@x.com"]
  );
});

test("avisa al turista solo si otro confirma o cancela su reserva", () => {
  const r = (estado, extra) => ({ email: "ana@x.com", estado, servicios: [{ title: "Tour" }], ...extra });
  assert.strictEqual(avisoDeEstado(r("pendiente"), r("cancelada", { motivoCancelacion: "Sin guía" })).motivo, "Sin guía");
  assert.strictEqual(avisoDeEstado(r("confirmada_usuario"), r("confirmada")).estado, "confirmada");
  assert.strictEqual(avisoDeEstado(r("pendiente"), r("cancelada", { motivoCancelacion: "Cancelada por el usuario" })), null);
  assert.strictEqual(avisoDeEstado(r("pendiente"), r("confirmada_usuario")), null);
  assert.strictEqual(avisoDeEstado(r("cancelada"), r("cancelada")), null);
});
