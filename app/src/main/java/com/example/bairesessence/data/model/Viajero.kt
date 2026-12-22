package com.example.bairesessence.data.model

/** Documento y fecha de nacimiento ("yyyy-MM-dd") del turista. Se cargan una vez y completan sus reservas. */
data class Viajero(val dni: String = "", val fechaNacimiento: String = "")

/** El titular de una reserva con lo que le falte tomado del perfil. Lo que ya tiene no se pisa. */
fun completarTitular(titular: Map<*, *>?, nombre: String, viajero: Viajero): Map<String, Any> {
    fun dato(campo: String, reserva: String) = (titular?.get(campo) as? String)?.takeIf { it.isNotBlank() } ?: reserva
    return mapOf(
        "nombre" to dato("nombre", nombre),
        "dni" to dato("dni", viajero.dni),
        "fechaNacimiento" to dato("fechaNacimiento", viajero.fechaNacimiento)
    )
}

/** "1990-05-01" -> "01/05/1990", como se escribe en la app; lo que no es una fecha queda igual. */
fun fechaEscrita(iso: String): String =
    Regex("""(\d{4})-(\d{2})-(\d{2})""").matchEntire(iso)?.destructured?.let { (a, m, d) -> "$d/$m/$a" } ?: iso

/** "1/5/1990" -> "1990-05-01", como la guarda la web; null si no es una fecha que exista. */
fun fechaIso(escrita: String): String? {
    val (d, m, a) = Regex("""(\d{1,2})[/-](\d{1,2})[/-](\d{4})""").matchEntire(escrita.trim())?.destructured ?: return null
    val iso = "$a-${m.padStart(2, '0')}-${d.padStart(2, '0')}"
    return iso.takeIf { isoUtc(utcMillis(it)?.let { ms -> java.util.Date(ms) }) == it }
}
