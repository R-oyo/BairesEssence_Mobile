package com.example.bairesessence.data.model

import com.example.bairesessence.R
import com.example.bairesessence.core.idioma.texto

data class Servicio(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val image: String = "",
    // Galería ordenada; si está vacía se usa solo la portada (image)
    val imagenes: List<String> = emptyList(),
    // Crédito de cada foto de `imagenes` (mismo orden), p. ej. "Foto: Autor · CC BY-SA 4.0"
    val imagenesCreditos: List<String> = emptyList(),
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
    val companyId: String = "",
    val oferta: Oferta = Oferta(),
    // Traducciones que carga la web al guardar el servicio (mismos nombres en Firestore)
    @Suppress("PropertyName") val title_en: String = "",
    @Suppress("PropertyName") val description_en: String = "",
    @Suppress("PropertyName") val incluye_en: String = ""
) {
    // Texto en el idioma de la app; sin traducción queda el español
    fun titulo(idioma: String) = traducido(idioma, title_en, title)
    fun descripcion(idioma: String) = traducido(idioma, description_en, description)
    fun queIncluye(idioma: String) = traducido(idioma, incluye_en, incluye)

    fun duracionEn(idioma: String) = fichaEn(idioma, duracion)
    fun idiomasEn(idioma: String) = fichaEn(idioma, this.idioma)
    fun categoriaEn(idioma: String) = fichaEn(idioma, categoria)

    // MyMemory (traductor de la web) devolvía el aviso de cuota agotada como si
    // fuera la traducción, y así quedó guardado en varios servicios
    private fun traducido(idioma: String, ingles: String, original: String) =
        if (idioma == "en" && ingles.isNotBlank() && !ES_ERROR.containsMatchIn(ingles)) ingles else original

    val galeria: List<String> get() =
        imagenes.ifEmpty { listOf(image) }.filter { it.isNotBlank() }.distinct()
    fun creditoDe(url: String): String? =
        imagenesCreditos.getOrNull(imagenes.indexOf(url))?.takeIf { it.isNotBlank() }
    val tieneMapa: Boolean get() = lat != 0.0 && lng != 0.0
    val tienePrecio: Boolean get() = precio > 0.0
    val precioFormateado: String get() =
        if (tienePrecio) "$${"%,.0f".format(precio).replace(",", ".")}" else texto(R.string.precio_consultar)
    /** true si se ofrece al menos un día del viaje. Mismo criterio que disponibleEn() de la web. */
    fun disponibleEn(checkin: String, checkout: String): Boolean =
        oferta.diasPosibles(checkin, checkout) != null
}

// Se cargan en español y sin traducción aparte. Mismas palabras que glosario.js de la web.
private val FICHA = mapOf(
    "todo el día" to "All day", "medio día" to "Half day", "horas" to "hours", "hora" to "hour",
    "minutos" to "minutes", "días" to "days", "día" to "day",
    "español" to "Spanish", "inglés" to "English", "portugués" to "Portuguese", "francés" to "French",
    "italiano" to "Italian", "alemán" to "German", "chino" to "Chinese", "japonés" to "Japanese",
    "experiencias" to "Experiences", "gastronomía" to "Food & drinks", "gastronomia" to "Food & drinks", "traslados" to "Transfers"
)
private val REGEX_FICHA = Regex("(?<!\\p{L})(${FICHA.keys.joinToString("|")})(?!\\p{L})", RegexOption.IGNORE_CASE)

private fun fichaEn(idioma: String, texto: String) =
    if (idioma == "en") REGEX_FICHA.replace(texto) { FICHA[it.value.lowercase()] ?: it.value } else texto

private val ES_ERROR = Regex("MYMEMORY WARNING|QUERY LENGTH LIMIT|INVALID LANGUAGE PAIR", RegexOption.IGNORE_CASE)
