package com.example.bairesessence.data.model

/** Reservas con fechas que se cruzan. Mismo criterio que viajes.js de la web. */
data class Viaje(val checkin: String, val checkout: String, val reservas: List<Map<String, Any>>) {
    val id: String get() = reservas.first()["id"] as? String ?: checkin
    fun termino(hoy: String = hoyIso()) = checkout < hoy

    /** Las actividades por día y horario; las que no tienen día van al final con la clave "". */
    val agenda: List<Pair<String, List<ActividadDelViaje>>> get() =
        reservas.flatMap { r ->
            (r["servicios"] as? List<*>).orEmpty().filterIsInstance<Map<*, *>>().map { ActividadDelViaje(it, r) }
        }
            .groupBy { it.servicio["fecha"] as? String ?: "" }
            .mapValues { (_, lista) -> lista.sortedBy { it.servicio["horario"] as? String ?: "" } }
            .toList()
            .sortedWith(compareBy({ it.first.isEmpty() }, { it.first }))
}

data class ActividadDelViaje(val servicio: Map<*, *>, val reserva: Map<String, Any>)

/** Los viajes del turista, sin las reservas canceladas: primero los que vienen y después los terminados. */
fun agruparPorViaje(reservas: List<Map<String, Any>>, hoy: String = hoyIso()): List<Viaje> {
    val viajes = mutableListOf<Viaje>()
    reservas
        .filter { it["estado"] != "cancelada" && utcMillis(it["checkin"] as? String) != null && utcMillis(it["checkout"] as? String) != null }
        .sortedBy { it["checkin"] as String }
        .forEach { r ->
            val ultimo = viajes.lastOrNull()
            if (ultimo != null && (r["checkin"] as String) <= ultimo.checkout)
                viajes[viajes.lastIndex] = ultimo.copy(
                    checkout = maxOf(ultimo.checkout, r["checkout"] as String), reservas = ultimo.reservas + r)
            else viajes += Viaje(r["checkin"] as String, r["checkout"] as String, listOf(r))
        }
    val (terminados, porVenir) = viajes.partition { it.termino(hoy) }
    return porVenir + terminados.reversed()
}
