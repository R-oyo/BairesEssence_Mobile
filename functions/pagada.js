const { FieldValue } = require("firebase-admin/firestore");

// Marca la reserva "pagada" con los datos del pago (pagoId, metodoPago y
// montoPagado, los mismos campos que escribe el webhook de la web), en transacción. Los
// avisos repetidos o fuera de orden no la tocan si ya está pagada. Si ya no
// está "confirmada" (por ejemplo, el seller la canceló mientras el turista
// pagaba), guarda el pago sin cambiar el estado para que el admin lo
// devuelva o lo resuelva a mano.
async function marcarPagada(db, reservaId, datosPago) {
  const ref = db.collection("reservas").doc(String(reservaId));
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    if (!snap.exists) {
      console.warn(`Pago para una reserva que no existe: ${reservaId}`);
      return;
    }
    const estado = snap.get("estado");
    if (estado === "pagada") return;
    const updatedAt = FieldValue.serverTimestamp();
    datosPago = { ...datosPago, fechaPago: updatedAt };
    if (estado !== "confirmada") {
      console.warn(`Pago recibido para la reserva ${reservaId} en estado "${estado}"; no se marca pagada.`);
      tx.update(ref, { ...datosPago, pagoSinAplicar: true, updatedAt });
      return;
    }
    tx.update(ref, { ...datosPago, estado: "pagada", updatedAt });
  });
}

module.exports = { marcarPagada };
