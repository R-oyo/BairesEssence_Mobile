// Lugares por día de cada experiencia: "servicios/{id}.cupoMaximo" es el tope y
// "servicios/{id}/cupos/{fecha}.ocupados" lo que ya se reservó ese día.
// Ocuparlos lo hace el cliente en la misma transacción en que reserva o cambia
// la reserva (web y app). Acá solo se liberan: las reglas no dejan que el
// turista baje "ocupados", porque podría vaciar el cupo de los demás.

// { "id/fecha": personas } que ocupa una reserva; cancelada o borrada = nada.
function lugaresOcupados(reserva) {
  if (!reserva || reserva.estado === "cancelada") return {};
  const lugares = {};
  for (const s of Array.isArray(reserva.servicios) ? reserva.servicios : []) {
    if (!s?.id || !s.fecha) continue;
    const clave = `${s.id}/${s.fecha}`;
    lugares[clave] = (lugares[clave] || 0) + (Number(s.personas) || 1);
  }
  return lugares;
}

// Lugares que se liberan en cada servicio y día.
function lugaresALiberar(antes, despues) {
  const a = lugaresOcupados(antes);
  const d = lugaresOcupados(despues);
  return Object.fromEntries(
    Object.entries(a).map(([clave, n]) => [clave, n - (d[clave] || 0)]).filter(([, n]) => n > 0)
  );
}

// Libera los lugares en una transacción. "eventId" evita repetirlo: Firestore
// puede entregar el mismo evento más de una vez.
async function liberarLugares(db, eventId, antes, despues) {
  const liberar = Object.entries(lugaresALiberar(antes, despues));
  if (liberar.length === 0) return;

  await db.runTransaction(async (tx) => {
    const eventoRef = db.collection("eventosCupo").doc(eventId);
    const refs = liberar.map(([clave]) => {
      const [id, fecha] = clave.split("/");
      return db.collection("servicios").doc(id).collection("cupos").doc(fecha);
    });
    const [evento, ...snaps] = await tx.getAll(eventoRef, ...refs);
    if (evento.exists) return;
    snaps.forEach((snap, i) => {
      if (!snap.exists) return; // sin límite de cupo ese día
      tx.update(refs[i], { ocupados: Math.max(0, (snap.get("ocupados") || 0) - liberar[i][1]) });
    });
    tx.set(eventoRef, { liberados: Object.fromEntries(liberar), fecha: new Date() });
  });
}

module.exports = { lugaresALiberar, liberarLugares };
