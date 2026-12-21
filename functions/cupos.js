// Mantiene "cupoActual" de los servicios cuando una reserva ya creada cambia.
// Al crearla, el cupo lo descuenta el cliente en su transacción (web y app);
// acá se devuelve si se cancela o se borra, y se ajusta si cambia la cantidad
// de personas. Las reglas no dejan que el turista suba el cupo, por eso va en
// el backend.

// { servicioId: personas } que ocupa una reserva; cancelada o borrada = nada.
function lugaresOcupados(reserva) {
  if (!reserva || reserva.estado === "cancelada") return {};
  const lugares = {};
  for (const s of Array.isArray(reserva.servicios) ? reserva.servicios : []) {
    if (!s?.id) continue;
    lugares[s.id] = (lugares[s.id] || 0) + (Number(s.personas) || 1);
  }
  return lugares;
}

// Lugares a devolver (positivo) o a descontar (negativo) por servicio.
function ajusteDeCupos(antes, despues) {
  const a = lugaresOcupados(antes);
  const d = lugaresOcupados(despues);
  const ajuste = {};
  for (const id of new Set([...Object.keys(a), ...Object.keys(d)])) {
    const delta = (a[id] || 0) - (d[id] || 0);
    if (delta !== 0) ajuste[id] = delta;
  }
  return ajuste;
}

// Aplica el ajuste en una transacción. "eventId" evita repetirlo: Firestore
// puede entregar el mismo evento más de una vez.
async function ajustarCupos(db, eventId, antes, despues) {
  if (!antes) return; // reserva nueva: ya descontó el cliente
  const ajuste = ajusteDeCupos(antes, despues);
  const ids = Object.keys(ajuste);
  if (ids.length === 0) return;

  await db.runTransaction(async (tx) => {
    const eventoRef = db.collection("eventosCupo").doc(eventId);
    const refs = ids.map((id) => db.collection("servicios").doc(id));
    const [evento, ...snaps] = await tx.getAll(eventoRef, ...refs);
    if (evento.exists) return;
    snaps.forEach((snap, i) => {
      const maximo = snap.exists ? snap.get("cupoMaximo") : null;
      if (maximo == null) return; // borrado o sin límite de cupo
      const actual = snap.get("cupoActual") ?? maximo;
      tx.update(refs[i], { cupoActual: Math.min(maximo, Math.max(0, actual + ajuste[ids[i]])) });
    });
    tx.set(eventoRef, { ajuste, fecha: new Date() });
  });
}

module.exports = { ajusteDeCupos, ajustarCupos };
