package com.example.bairesessence.data.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
