const { test } = require("node:test");
const assert = require("node:assert");
const { lugaresALiberar } = require("./cupos");
const { viajeTerminado, hoyEnArgentina } = require("./finalizar");
const { emailRecibida, emailDeEstado, emailsDeAviso } = require("./emails");

const reserva = (estado, ...servicios) => ({ estado, servicios });
const tour = (personas, fecha = "2026-12-28", id = "a") => ({ id, title: "Tour", personas, fecha });

test("cancelar o borrar libera los lugares de cada día", () => {
  const s = [tour(2), tour(1, "2026-12-29", "b")];
  const esperado = { "a/2026-12-28": 2, "b/2026-12-29": 1 };
  assert.deepStrictEqual(lugaresALiberar(reserva("pendiente", ...s), reserva("cancelada", ...s)), esperado);
  assert.deepStrictEqual(lugaresALiberar(reserva("pendiente", ...s), undefined), esperado);
});

test("borrar una cancelada no libera dos veces", () => {
  assert.deepStrictEqual(lugaresALiberar(reserva("cancelada", tour(2)), undefined), {});
});

test("cambiar de día libera el anterior; bajar personas, la diferencia", () => {
  assert.deepStrictEqual(lugaresALiberar(reserva("pendiente", tour(2)), reserva("pendiente", tour(2, "2026-12-30"))), { "a/2026-12-28": 2 });
  assert.deepStrictEqual(lugaresALiberar(reserva("pendiente", tour(5)), reserva("pendiente", tour(2))), { "a/2026-12-28": 3 });
});

test("sumar personas, confirmar, pagar o finalizar no libera nada", () => {
  assert.deepStrictEqual(lugaresALiberar(reserva("pendiente", tour(2)), reserva("pendiente", tour(5))), {});
  assert.deepStrictEqual(lugaresALiberar(reserva("confirmada", tour(2)), reserva("pagada", tour(2))), {});
  assert.deepStrictEqual(lugaresALiberar(reserva("pagada", tour(2)), reserva("finalizada", tour(2))), {});
  assert.deepStrictEqual(lugaresALiberar(undefined, reserva("pendiente", tour(2))), {});
  assert.deepStrictEqual(lugaresALiberar(reserva("pendiente", { id: "a", personas: 2 }), undefined), {});
});

test("el viaje termina el día después de la salida", () => {
  assert.ok(viajeTerminado("2026-12-20", "2026-12-21"));
  assert.ok(viajeTerminado("20/12/2026", "2026-12-21"));
  assert.ok(!viajeTerminado("2026-12-21", "2026-12-21"));
  assert.ok(!viajeTerminado("", "2026-12-21"));
  assert.ok(!viajeTerminado("pronto", "2026-12-21"));
  assert.strictEqual(hoyEnArgentina(new Date("2026-12-22T01:00:00Z")), "2026-12-21");
});

const base = { email: "ana@x.com", fullname: "Ana", checkin: "2026-12-28", checkout: "2026-12-30",
  servicios: [{ id: "a", title: "Tour de Grafitis en Barracas", personas: 2, fecha: "2026-12-28", horario: "21:00" }] };

test("el email de reserva sale en el idioma del turista", () => {
  const es = emailRecibida(base);
  assert.strictEqual(es.to, "ana@x.com");
  assert.strictEqual(es.subject, "Recibimos tu reserva");
  assert.match(es.text, /Tour de Grafitis en Barracas: 2 personas, 28 de diciembre, 21:00/);
  const en = emailRecibida({ ...base, idioma: "en" });
  assert.strictEqual(en.subject, "We got your booking");
  assert.match(en.text, /2 people, December 28, 21:00/);
  assert.strictEqual(emailRecibida({ ...base, idioma: "fr" }).subject, "Recibimos tu reserva");
  assert.strictEqual(emailRecibida({ ...base, email: "" }), null);
});

test("lo que escribe el turista no entra como HTML", () => {
  assert.ok(!emailRecibida({ ...base, fullname: "<img src=x>" }).html.includes("<img"));
  assert.ok(!emailsDeAviso({ ...base, fullname: "A\r\nBcc: b@x.com" }, [], "admin@x.com")[0].subject.includes("\n"));
});

test("avisa al turista solo si otro confirma o cancela su reserva", () => {
  const r = (estado, extra) => ({ ...base, estado, ...extra });
  assert.match(emailDeEstado(r("pendiente"), r("cancelada", { motivoCancelacion: "Sin guía" })).text, /Motivo: Sin guía/);
  assert.strictEqual(emailDeEstado(r("confirmada_usuario"), r("confirmada", { idioma: "en" })).subject, "Your booking is confirmed");
  assert.strictEqual(emailDeEstado(r("pendiente"), r("cancelada", { motivoCancelacion: "Cancelada por el usuario" })), null);
  assert.strictEqual(emailDeEstado(r("pendiente"), r("confirmada_usuario")), null);
  assert.strictEqual(emailDeEstado(r("pagada"), r("finalizada")), null);
  assert.strictEqual(emailDeEstado(r("cancelada"), r("cancelada")), null);
});

test("el aviso va a cada empresa y al admin, sin repetidos ni vacíos", () => {
  const avisos = emailsDeAviso(base, [{ email: "Tango@x.com " }, { email: "" }, undefined, { email: "tango@x.com" }], "admin@x.com");
  assert.deepStrictEqual(avisos.map((a) => a.to), ["tango@x.com", "admin@x.com"]);
});
