package com.example.bairesessence.data.model

data class ItemCarrito(
    val servicioId: String,
    val title: String,
    val image: String,
    val precio: Double,
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val ubicacion: String = "",
    val personas: Int = 1,
    val whatsapp: String = "",
    val oferta: Oferta = Oferta(),
    val fecha: String = "", // día de la actividad, "yyyy-MM-dd"
    val horario: String = "", // "HH:mm"
    val tituloEn: String = ""
) {
    /** Para mostrar. La reserva guarda `title`, que es el que leen la empresa y el panel. */
    fun titulo(idioma: String) = if (idioma == "en" && tituloEn.isNotBlank()) tituloEn else title

    /** Día y horario elegidos, si valen para el viaje. */
    fun diaPara(checkin: String, checkout: String) = oferta.diaPara(fecha, checkin, checkout)
    val horarioElegido: String get() = oferta.horarioPara(horario)
    fun listo(checkin: String, checkout: String) =
        diaPara(checkin, checkout).isNotBlank() && (oferta.horarios.isEmpty() || horarioElegido.isNotBlank())
    val subtotal: Double get() = precio * personas
    val precioFormateado: String get() = "$${"%,.0f".format(precio).replace(",", ".")}"
    val subtotalFormateado: String get() = "$${"%,.0f".format(subtotal).replace(",", ".")}"
}

fun Servicio.paraCarrito(personas: Int = 1) = ItemCarrito(
    servicioId = id, title = title, image = image,
    precio = precio, lat = lat, lng = lng,
    ubicacion = ubicacion, personas = personas,
    whatsapp = whatsapp, oferta = oferta, tituloEn = titulo("en")
)

