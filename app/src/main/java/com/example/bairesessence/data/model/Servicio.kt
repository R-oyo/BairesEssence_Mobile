package com.example.bairesessence.data.model

import com.example.bairesessence.R
import com.example.bairesessence.core.idioma.texto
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
    // Traducciones que carga la web al guardar el servicio (mismos nombres en Firestore)
    @Suppress("PropertyName") val title_en: String = "",
    @Suppress("PropertyName") val description_en: String = "",
    @Suppress("PropertyName") val incluye_en: String = "",
    val rating: Double = 4.5,
    val timestamp: Timestamp? = null
) {
    // Texto en el idioma de la app; sin traducción queda el español
    fun titulo(idioma: String) = traducido(idioma, title_en, title)
    fun descripcion(idioma: String) = traducido(idioma, description_en, description)
    fun queIncluye(idioma: String) = traducido(idioma, incluye_en, incluye)

    // MyMemory (traductor de la web) devolvía el aviso de cuota agotada como si
    // fuera la traducción, y así quedó guardado en varios servicios
    private fun traducido(idioma: String, ingles: String, original: String) =
        if (idioma == "en" && ingles.isNotBlank() && !ES_ERROR.containsMatchIn(ingles)) ingles else original

    val galeria: List<String> get() =
        imagenes.ifEmpty { listOf(image) }.filter { it.isNotBlank() }.distinct()
    fun creditoDe(url: String): String? =
        imagenesCreditos.getOrNull(imagenes.indexOf(url))?.takeIf { it.isNotBlank() }
    val cuposDisponibles: Int? get() = cupoMaximo?.let { cupoActual ?: it }
    val tieneMapa: Boolean get() = lat != 0.0 && lng != 0.0
    val tienePrecio: Boolean get() = precio > 0.0
    val precioFormateado: String get() =
        if (tienePrecio) "$${"%,.0f".format(precio).replace(",", ".")}" else texto(R.string.precio_consultar)
    /** Fechas en que se ofrece, "yyyy-MM-dd"; null si no tiene límite. */
    val desdeIso: String? get() = isoUtc(from?.toDate())
    val hastaIso: String? get() = isoUtc(until?.toDate())

    /** true si se ofrece al menos un día del viaje. Mismo criterio que disponibleEn() de la web. */
    fun disponibleEn(checkin: String, checkout: String): Boolean =
        fechasSeCruzan(desdeIso, hastaIso, checkin, checkout)
}

/** Compara fechas "yyyy-MM-dd"; un límite null no restringe. */
fun fechasSeCruzan(desde: String?, hasta: String?, checkin: String, checkout: String): Boolean =
    (desde == null || checkout >= desde) && (hasta == null || checkin <= hasta)

private val ES_ERROR = Regex("MYMEMORY WARNING|QUERY LENGTH LIMIT|INVALID LANGUAGE PAIR", RegexOption.IGNORE_CASE)
