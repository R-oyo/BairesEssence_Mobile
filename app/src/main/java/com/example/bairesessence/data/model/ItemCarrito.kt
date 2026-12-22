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
    // Fechas en que se ofrece ("yyyy-MM-dd"); null si no tiene límite
    val desde: String? = null,
    val hasta: String? = null
) {
    val subtotal: Double get() = precio * personas
    val precioFormateado: String get() = "$${"%,.0f".format(precio).replace(",", ".")}"
    val subtotalFormateado: String get() = "$${"%,.0f".format(subtotal).replace(",", ".")}"
}

fun Servicio.paraCarrito(personas: Int = 1) = ItemCarrito(
    servicioId = id, title = title, image = image,
    precio = precio, lat = lat, lng = lng,
    ubicacion = ubicacion, personas = personas,
    whatsapp = whatsapp, desde = desdeIso, hasta = hastaIso
)

