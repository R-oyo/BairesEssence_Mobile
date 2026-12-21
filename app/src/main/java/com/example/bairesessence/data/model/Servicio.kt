package com.example.bairesessence.data.model

import com.google.firebase.Timestamp

data class Servicio(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val image: String = "",
    // Galería ordenada; si está vacía se usa solo la portada (image)
    val imagenes: List<String> = emptyList(),
    // Crédito de cada foto de `imagenes` (mismo orden), p. ej. "Foto: Autor · CC BY-SA 4.0"
    val imagenesCreditos: List<String> = emptyList(),
    @get:com.google.firebase.firestore.Exclude
    @set:com.google.firebase.firestore.Exclude
    var precio: Double = 0.0,
    val categoria: String = "",
    val duracion: String = "",
    val idioma: String = "",
    val ubicacion: String = "",
    val lat: Double = 0.0,
    val lng: Double = 0.0,
    val incluye: String = "",
    val activo: Boolean = true,
    val whatsapp: String = "",
    val from: Timestamp? = null,
    val until: Timestamp? = null,
    val companyId: String = "",
    val cupoMaximo: Int? = null, // null: sin límite
    val cupoActual: Int? = null,
    val rating: Double = 4.5,
    val timestamp: Timestamp? = null
) {
    val galeria: List<String> get() =
        imagenes.ifEmpty { listOf(image) }.filter { it.isNotBlank() }.distinct()
    fun creditoDe(url: String): String? =
        imagenesCreditos.getOrNull(imagenes.indexOf(url))?.takeIf { it.isNotBlank() }
    val cuposDisponibles: Int? get() = cupoMaximo?.let { cupoActual ?: it }
    val tieneMapa: Boolean get() = lat != 0.0 && lng != 0.0
    val tienePrecio: Boolean get() = precio > 0.0
    val precioFormateado: String get() =
        if (tienePrecio) "$${"%,.0f".format(precio).replace(",", ".")}" else "A consultar"
    val fechaDesde: String? get() = from?.toDate()?.let {
        java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.Builder().setLanguage("es").setRegion("AR").build()).format(it)
    }
    val fechaHasta: String? get() = until?.toDate()?.let {
        java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.Builder().setLanguage("es").setRegion("AR").build()).format(it)
    }
}
