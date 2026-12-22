package com.example.bairesessence.data.model

/**
 * Varias actividades en una reserva, con descuento. Los que no tienen
 * "companyId" los recomienda Baires Essence; los otros son todas las
 * actividades de una agencia. Mismas cuentas que paquetes.js de la web.
 */
data class Paquete(
    val id: String = "",
    val companyId: String = "",
    val agencia: String = "",
    val nombre: String = "",
    @Suppress("PropertyName") val nombre_en: String = "",
    val descripcion: String = "",
    @Suppress("PropertyName") val descripcion_en: String = "",
    val servicios: List<String> = emptyList(),
    val descuento: Int = 0, // porcentaje
    val imagen: String = "",
    val orden: Int = 99
) {
    fun nombre(idioma: String) = if (idioma == "en" && nombre_en.isNotBlank()) nombre_en else nombre
    fun descripcion(idioma: String) = if (idioma == "en" && descripcion_en.isNotBlank()) descripcion_en else descripcion

    /** Lo que guarda la reserva; las reglas controlan que coincida con el paquete publicado. */
    fun paraReserva(): Map<String, Any> = mapOf(
        "id" to id, "nombre" to nombre, "nombre_en" to nombre_en, "descuento" to descuento, "servicios" to servicios
    )
}

/** El paquete guardado en una reserva, o null si no tiene. */
fun paqueteDe(reserva: Map<String, Any?>): Paquete? {
    val p = reserva["paquete"] as? Map<*, *> ?: return null
    return Paquete(
        id = p["id"] as? String ?: "",
        nombre = p["nombre"] as? String ?: "",
        nombre_en = p["nombre_en"] as? String ?: "",
        servicios = (p["servicios"] as? List<*>)?.filterIsInstance<String>().orEmpty(),
        descuento = numero(p["descuento"])?.toInt() ?: 0
    )
}

/** Precio por persona con el descuento, a pesos enteros como lo cobra el pago. */
fun conDescuento(precio: Double, descuento: Int): Double = Math.round(precio * (100 - descuento) / 100).toDouble()

/** El descuento vale solo si están todas las actividades del paquete. */
fun Paquete?.completoEn(ids: Collection<String>): Boolean =
    this != null && servicios.isNotEmpty() && ids.containsAll(servicios)

/** Precio por persona de cada servicio (id -> precio de lista), con el descuento del paquete si corresponde. */
fun preciosFinales(precios: Map<String, Double>, paquete: Paquete?): Map<String, Double> {
    if (paquete == null || !paquete.completoEn(precios.keys)) return precios
    return precios.mapValues { (id, precio) -> if (id in paquete.servicios) conDescuento(precio, paquete.descuento) else precio }
}

/** Total de los servicios de una reserva, como los guarda Firestore. */
fun totalDe(servicios: List<Map<*, *>>, paquete: Paquete?): Double {
    val finales = preciosFinales(servicios.associate { (it["id"] as? String ?: "") to (numero(it["price"]) ?: 0.0) }, paquete)
    return servicios.sumOf { (finales[it["id"] as? String ?: ""] ?: 0.0) * (numero(it["personas"])?.toInt() ?: 1) }
}

// ── Agenda sugerida ──────────────────────────────────────

data class Turno(val fecha: String = "", val horario: String = "")

/** "2.5 horas" -> 2.5, "4-8 horas" -> 8, "Todo el día" -> 10 */
fun horasDe(duracion: String): Double {
    if (Regex("todo el d[ií]a", RegexOption.IGNORE_CASE).containsMatchIn(duracion)) return 10.0
    return Regex("""\d+(?:[.,]\d+)?""").findAll(duracion).map { it.value.replace(',', '.').toDouble() }.maxOrNull() ?: 1.0
}

private const val TRASLADO = 60 // minutos entre una actividad y la siguiente
private const val DIA_MS = 86_400_000L

private fun diasEntre(desde: String, hasta: String): List<String> {
    val inicio = utcMillis(desde) ?: return emptyList()
    return generateSequence(inicio) { it + DIA_MS }.take(60)
        .map { isoUtc(java.util.Date(it))!! }.takeWhile { it <= hasta }.toList()
}

// Reparte las actividades sin que se pisen: primero las largas y las de horario más
// justo, cada una en el día más libre. Los traslados van al final y al primer día con
// lugar. Las que no entran quedan con la fecha vacía, para elegirla a mano.
private fun repartir(servicios: List<Servicio>, diasDe: (Servicio) -> List<String>): Map<String, Turno> {
    val ocupado = mutableMapOf<String, MutableList<IntRange>>()
    fun esTraslado(s: Servicio) = s.categoria == "Traslados"
    fun carga(dia: String) = ocupado[dia].orEmpty().sumOf { it.last - it.first }
    val orden = servicios.sortedWith(
        compareBy<Servicio> { esTraslado(it) }.thenByDescending { horasDe(it.duracion) }.thenBy { it.oferta.horarios.size }
    )
    return orden.associate { s ->
        val dias = diasDe(s).let { if (esTraslado(s)) it else it.sortedBy(::carga) }
        // De 8 en adelante, salvo que solo se ofrezca más temprano
        val horarios = s.oferta.horarios.let { todos -> todos.filter { it >= "08:00" }.ifEmpty { todos } }
        val largo = (horasDe(s.duracion) * 60).toInt()
        s.id to (dias.firstNotNullOfOrNull { dia ->
            if (horarios.isEmpty()) return@firstNotNullOfOrNull Turno(dia)
            val horario = horarios.firstOrNull { h ->
                val inicio = minutos(h)!!
                ocupado[dia].orEmpty().all { inicio >= it.last + TRASLADO || inicio + largo + TRASLADO <= it.first }
            } ?: return@firstNotNullOfOrNull null
            ocupado.getOrPut(dia) { mutableListOf() }.add(minutos(horario)!!..minutos(horario)!! + largo)
            Turno(dia, horario)
        } ?: Turno())
    }
}

fun armarAgenda(servicios: List<Servicio>, checkin: String, checkout: String, hoy: String = hoyIso()): Map<String, Turno> =
    repartir(servicios) { s ->
        s.oferta.diasPosibles(checkin, checkout, hoy)?.let { (min, max) -> diasEntre(min, max) }.orEmpty()
    }

/** Cuántos días de viaje hacen falta para que entren todas. */
fun diasNecesarios(servicios: List<Servicio>): Int =
    (1 until servicios.size).firstOrNull { n ->
        val dias = diasEntre("2000-01-01", "2000-01-%02d".format(java.util.Locale.US, n))
        repartir(servicios) { dias }.values.all { it.fecha.isNotBlank() }
    } ?: maxOf(1, servicios.size)
