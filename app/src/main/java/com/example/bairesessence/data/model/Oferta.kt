package com.example.bairesessence.data.model

/**
 * Cuándo se ofrece una experiencia y para cuántos por día. Mismo criterio que
 * disponibilidad.js de la web. Los null no restringen.
 */
data class Oferta(
    val desde: String? = null, // "yyyy-MM-dd"
    val hasta: String? = null,
    val horaDesde: String? = null, // "HH:mm", horarios de inicio
    val horaHasta: String? = null,
    val cupoMaximo: Int? = null // personas por día
) {
    /** Primer y último día en que se puede hacer durante el viaje, o null si ninguno. */
    fun diasPosibles(checkin: String, checkout: String, hoy: String = hoyIso()): Pair<String, String>? {
        if (checkin.isBlank() || checkout.isBlank()) return null
        val min = listOfNotNull(checkin, desde, hoy).max()
        val max = listOfNotNull(checkout, hasta).min()
        return if (min <= max) min to max else null
    }

    /** [fecha] si vale para el viaje; si solo hay un día posible, ese; si no, "". */
    fun diaPara(fecha: String, checkin: String, checkout: String, hoy: String = hoyIso()): String {
        val (min, max) = diasPosibles(checkin, checkout, hoy) ?: return ""
        return if (min == max) min else fecha.takeIf { it in min..max } ?: ""
    }

    /** Horarios de inicio cada 30 minutos; vacío si no tiene horario cargado. */
    val horarios: List<String> get() {
        val inicio = minutos(horaDesde) ?: return emptyList()
        val fin = maxOf(inicio, minutos(horaHasta) ?: inicio)
        return (inicio..fin step 30).map { "%02d:%02d".format(java.util.Locale.US, it / 60, it % 60) }
    }

    fun horarioPara(horario: String): String = horarios.singleOrNull() ?: horario
}

internal fun minutos(hora: String?): Int? =
    Regex("""(\d{2}):(\d{2})""").matchEntire(hora.orEmpty())?.destructured?.let { (h, m) -> h.toInt() * 60 + m.toInt() }

/** Número guardado como número o como texto (los servicios cargados por script tienen texto). */
fun numero(valor: Any?): Double? = when (valor) {
    is Number -> valor.toDouble()
    is String -> valor.trim().toDoubleOrNull()
    else -> null
}

/** Personas por "servicio/día" de una reserva; lo que no tiene día no ocupa lugar. */
fun personasPorDia(servicios: List<Map<*, *>>): Map<String, Int> =
    servicios.filter { !(it["id"] as? String).isNullOrBlank() && !(it["fecha"] as? String).isNullOrBlank() }
        .groupBy { "${it["id"]}/${it["fecha"]}" }
        .mapValues { (_, items) -> items.sumOf { numero(it["personas"])?.toInt() ?: 1 } }
