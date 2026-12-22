package com.example.bairesessence.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Fecha de hoy como la guardan las reservas ("yyyy-MM-dd"). */
fun hoyIso(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

/**
 * true si el viaje terminó antes de hoy. Acepta "yyyy-MM-dd" y el formato
 * viejo "dd/MM/yyyy"; con cualquier otra cosa devuelve false.
 * Mismo criterio que yaTermino() de la web.
 */
fun reservaTerminada(checkout: String?, hoy: String = hoyIso()): Boolean {
    val fecha = checkout?.trim().orEmpty()
    val iso = when {
        Regex("""\d{4}-\d{2}-\d{2}""").matches(fecha) -> fecha
        Regex("""\d{2}/\d{2}/\d{4}""").matches(fecha) -> fecha.split("/").reversed().joinToString("-")
        else -> return false
    }
    return iso < hoy
}

/** Viajes en curso o por venir, sin las canceladas y por fecha de llegada. */
fun reservasDelItinerario(reservas: List<Map<String, Any>>, hoy: String = hoyIso()): List<Map<String, Any>> =
    reservas
        .filter { it["estado"] != "cancelada" && !reservaTerminada(it["checkout"] as? String, hoy) }
        .sortedBy { it["checkin"] as? String ?: "" }

/** true si el viaje ya pasó y la reserva nunca llegó a pagarse. */
fun reservaVencida(reserva: Map<String, Any>, hoy: String = hoyIso()): Boolean =
    (reserva["estado"] as? String ?: "pendiente") in listOf("pendiente", "confirmada_usuario", "confirmada") &&
        reservaTerminada(reserva["checkout"] as? String, hoy)

/** Fecha de Firestore -> "yyyy-MM-dd" en UTC: el panel la guarda a medianoche UTC y en hora local se corre un día. */
fun isoUtc(fecha: Date?): String? = fecha?.let {
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(it)
}

/** "yyyy-MM-dd" -> medianoche UTC en milisegundos, como lo usan los calendarios de Material; null si no es una fecha. */
fun utcMillis(iso: String?): Long? {
    if (iso == null || !Regex("""\d{4}-\d{2}-\d{2}""").matches(iso)) return null
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.parse(iso)?.time
}

/** "28 dic · 21:00" de un servicio de la reserva, o null si todavía no tiene día. */
fun cuandoEs(servicio: Map<*, *>, idioma: String): String? {
    val fecha = (servicio["fecha"] as? String)?.takeIf { it.isNotBlank() } ?: return null
    val hora = (servicio["horario"] as? String)?.takeIf { it.isNotBlank() }
    // Espacios duros: el día y la hora no se separan en dos renglones
    return (rangoLegible(fecha, null, idioma) + (hora?.let { " · $it" } ?: "")).replace(' ', '\u00A0')
}

/** true si la actividad tiene día y cae dentro del viaje (al cambiar las fechas puede quedar afuera). */
fun tieneFecha(servicio: Map<*, *>, checkin: String?, checkout: String?): Boolean {
    val fecha = servicio["fecha"] as? String
    if (fecha.isNullOrBlank()) return false
    return utcMillis(checkin) == null || utcMillis(checkout) == null || fecha in checkin!!..checkout!!
}

/** "30 dic – 2 ene" / "Dec 30 – Jan 2". Lo que no es "yyyy-MM-dd" se muestra tal cual. */
fun rangoLegible(desde: String?, hasta: String?, idioma: String): String =
    listOfNotNull(desde, hasta).filter { it.isNotBlank() }.distinct()
        .joinToString(" – ") { fechaLegible(it, idioma) }

/** "martes 29 de diciembre" / "Tuesday, December 29", con mayúscula inicial. */
fun diaLegible(iso: String, idioma: String): String =
    fechaLegible(iso, idioma, if (idioma == "en") "EEEE, MMMM d" else "EEEE d 'de' MMMM").replaceFirstChar { it.uppercase() }

/** Con el año, para lo que puede durar más de uno. */
fun fechaConAnio(iso: String, idioma: String): String = fechaLegible(iso, idioma, if (idioma == "en") "MMM d, yyyy" else "d MMM yyyy")

private fun fechaLegible(iso: String, idioma: String, formato: String = if (idioma == "en") "MMM d" else "d MMM"): String {
    if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(iso)) return iso
    val fecha = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(iso) ?: return iso
    return SimpleDateFormat(formato, Locale.forLanguageTag(idioma)).format(fecha).replace(".", "")
}

/** Dato que falta para poder confirmar la reserva, o null si está completa. Lo mismo que pide la web. */
enum class DatoFaltante { FECHA, NOMBRE, DNI }

fun datoFaltante(reserva: Map<String, Any>): DatoFaltante? {
    val servicios = (reserva["servicios"] as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()
    val sinDia = servicios.any { !tieneFecha(it, reserva["checkin"] as? String, reserva["checkout"] as? String) }
    return if (sinDia) DatoFaltante.FECHA else datoFaltanteDelTitular(reserva)
}

fun datoFaltanteDelTitular(reserva: Map<String, Any>): DatoFaltante? {
    val titular = (reserva["pasajeros"] as? List<*>)?.firstOrNull() as? Map<*, *>
    return when {
        titular != null && (titular["nombre"] as? String).isNullOrBlank() -> DatoFaltante.NOMBRE
        (titular?.get("dni") as? String).isNullOrBlank() -> DatoFaltante.DNI
        else -> null
    }
}

/** Datos de la última reserva hecha, para la pantalla de éxito. */
data class ResumenReserva(
    val items: List<ItemCarrito>,
    val checkin: String,
    val checkout: String
)

/** Link de wa.me con el mensaje ya escrito; null si el teléfono no tiene números. */
fun linkWhatsapp(telefono: String, mensaje: String): String? {
    val numero = telefono.filter { it.isDigit() }
    if (numero.isEmpty()) return null
    return "https://wa.me/$numero?text=" + java.net.URLEncoder.encode(mensaje, "UTF-8").replace("+", "%20")
}
