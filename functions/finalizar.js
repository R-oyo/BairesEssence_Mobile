// Pasa a "finalizada" las reservas pagadas cuyo viaje ya terminó.

const hoyEnArgentina = (ahora = new Date()) =>
  new Intl.DateTimeFormat("en-CA", { timeZone: "America/Argentina/Buenos_Aires" }).format(ahora);

// "AAAA-MM-DD" o el viejo "DD/MM/AAAA"; con otra cosa, false.
// Mismo criterio que yaTermino() de la web y reservaTerminada() de la app.
function viajeTerminado(checkout, hoy) {
  const fecha = String(checkout || "").trim();
  const iso = /^\d{2}\/\d{2}\/\d{4}$/.test(fecha) ? fecha.split("/").reverse().join("-") : fecha;
  return /^\d{4}-\d{2}-\d{2}$/.test(iso) && iso < hoy;
}

async function finalizarViajes(db, hoy = hoyEnArgentina()) {
  const snap = await db.collection("reservas").where("estado", "==", "pagada").get();
  const terminadas = snap.docs.filter((d) => viajeTerminado(d.get("checkout"), hoy));
  // Con lastUpdateTime no pisa una reserva que alguien cambió en el medio
  const res = await Promise.allSettled(terminadas.map((d) =>
    d.ref.update({ estado: "finalizada" }, { lastUpdateTime: d.updateTime })));
  res.filter((r) => r.status === "rejected").forEach((r) => console.error("No se pudo finalizar:", r.reason.message));
  return res.filter((r) => r.status === "fulfilled").length;
}

module.exports = { hoyEnArgentina, viajeTerminado, finalizarViajes };
