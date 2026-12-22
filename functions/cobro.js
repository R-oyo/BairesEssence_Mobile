// Arma el cobro de una reserva con los precios de "servicios", nunca con el
// "price" ni el "total" guardados en la reserva: esos los escribe el turista.
// preciosPorId: { [servicioId]: price } leído de Firestore (falta = borrado).
// paquete: el de la reserva, controlado por las reglas al crearla. Su descuento
// se aplica solo si la reserva conserva todas las actividades del paquete.
function calcularCobro(serviciosReserva, preciosPorId, paquete) {
  if (!Array.isArray(serviciosReserva) || serviciosReserva.length === 0) {
    throw new Error("La reserva no tiene servicios.");
  }
  const delPaquete = paquete?.servicios || [];
  const descuento = Number(paquete?.descuento);
  const conDescuento = descuento > 0 && descuento < 100 && delPaquete.length > 0
    && delPaquete.every((id) => serviciosReserva.some((s) => s?.id === id));
  const items = serviciosReserva.map((s) => {
    const precio = Number(preciosPorId[s?.id]);
    if (!(precio > 0)) throw new Error("Un servicio de la reserva ya no está disponible.");
    const personas = Number(s.personas);
    if (!Number.isInteger(personas) || personas < 1) {
      throw new Error("La cantidad de personas de la reserva no es válida.");
    }
    return {
      title: String(s.title || "Experiencia BairesEssence"),
      quantity: personas,
      // A pesos enteros, como lo muestran la web y la app
      unit_price: conDescuento && delPaquete.includes(s.id) ? Math.round(precio * (100 - descuento) / 100) : precio,
      currency_id: "ARS",
    };
  });
  const total = items.reduce((suma, i) => suma + i.unit_price * i.quantity, 0);
  return { items, total };
}

module.exports = { calcularCobro };
