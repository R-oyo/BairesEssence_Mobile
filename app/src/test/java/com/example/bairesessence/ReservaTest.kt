package com.example.bairesessence

import com.example.bairesessence.data.model.DatoFaltante
import com.example.bairesessence.data.model.Oferta
import com.example.bairesessence.data.model.cuandoEs
import com.example.bairesessence.data.model.datoFaltante
import com.example.bairesessence.data.model.isoUtc
import com.example.bairesessence.data.model.linkWhatsapp
import com.example.bairesessence.data.model.personasPorDia
import com.example.bairesessence.data.model.rangoLegible
import com.example.bairesessence.data.model.reservaTerminada
import com.example.bairesessence.data.model.reservaVencida
import com.example.bairesessence.data.model.reservasDelItinerario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReservaTest {

    private val hoy = "2026-12-21"

    @Test
    fun `una reserva con checkout pasado esta terminada`() {
        assertTrue(reservaTerminada("2026-12-20", hoy))
        assertTrue(reservaTerminada("03/01/2026", hoy))
    }

    @Test
    fun `la que termina hoy o despues sigue activa`() {
        assertFalse(reservaTerminada("2026-12-21", hoy))
        assertFalse(reservaTerminada("01/02/2027", hoy))
    }

    @Test
    fun `el itinerario muestra lo que esta en curso o por venir, por fecha`() {
        fun r(id: String, desde: String, hasta: String, estado: String = "pendiente") =
            mapOf("id" to id, "checkin" to desde, "checkout" to hasta, "estado" to estado)
        val lista = listOf(
            r("futura", "2027-01-10", "2027-01-12"),
            r("en curso", "2026-12-20", "2026-12-23", "pagada"),
            r("pasada", "2026-07-12", "2026-07-17"),
            r("cancelada", "2027-01-01", "2027-01-03", "cancelada")
        )
        assertEquals(listOf("en curso", "futura"), reservasDelItinerario(lista, hoy).map { it["id"] })
    }

    @Test
    fun `sin fecha valida no se considera terminada`() {
        assertFalse(reservaTerminada(null, hoy))
        assertFalse(reservaTerminada("", hoy))
        assertFalse(reservaTerminada("pronto", hoy))
    }

    @Test
    fun `el link de WhatsApp limpia el telefono y codifica el mensaje`() {
        assertEquals("https://wa.me/54911?text=Hola%20%26%20chau", linkWhatsapp("+54 9 11", "Hola & chau"))
        assertNull(linkWhatsapp("sin numero", "Hola"))
    }

    @Test
    fun `los dias posibles son los del viaje en que se ofrece`() {
        val o = Oferta(desde = "2026-12-01", hasta = "2026-12-29")
        assertEquals("2026-12-28" to "2026-12-29", o.diasPosibles("2026-12-28", "2026-12-30", hoy))
        assertNull(o.diasPosibles("2026-12-30", "2027-01-02", hoy))
        assertEquals(hoy to "2026-12-23", Oferta().diasPosibles("2026-12-20", "2026-12-23", hoy))
        assertNull(Oferta().diasPosibles("", "", hoy))
        assertEquals("2026-12-29", o.diaPara("", "2026-12-29", "2026-12-31", hoy)) // un solo día posible
        assertEquals("", o.diaPara("2026-12-30", "2026-12-28", "2026-12-31", hoy))
    }

    @Test
    fun `los horarios van cada 30 minutos`() {
        assertEquals(listOf("09:00", "09:30", "10:00"), Oferta(horaDesde = "09:00", horaHasta = "10:15").horarios)
        assertEquals("21:00", Oferta(horaDesde = "21:00").horarioPara(""))
        assertTrue(Oferta().horarios.isEmpty())
    }

    @Test
    fun `cuenta las personas por servicio y dia`() {
        val s = listOf(
            mapOf("id" to "a", "fecha" to "2026-12-28", "personas" to 2L),
            mapOf("id" to "a", "fecha" to "2026-12-28", "personas" to "1"),
            mapOf("id" to "b", "personas" to 4)
        )
        assertEquals(mapOf("a/2026-12-28" to 3), personasPorDia(s))
    }

    @Test
    fun `el rango de fechas se lee en el idioma de la app`() {
        assertEquals("30 dic – 2 ene", rangoLegible("2026-12-30", "2027-01-02", "es"))
        assertEquals("Dec 30 – Jan 2", rangoLegible("2026-12-30", "2027-01-02", "en"))
        assertEquals("03/01/2026", rangoLegible("03/01/2026", null, "es"))
    }

    @Test
    fun `para confirmar hacen falta nombre y DNI del titular`() {
        fun con(vararg p: Map<String, String>) = mapOf<String, Any>("pasajeros" to p.toList())
        assertEquals(DatoFaltante.DNI, datoFaltante(emptyMap()))
        assertEquals(DatoFaltante.NOMBRE, datoFaltante(con(mapOf("nombre" to "", "dni" to "1"))))
        assertEquals(DatoFaltante.DNI, datoFaltante(con(mapOf("nombre" to "Ana", "dni" to " "))))
        assertNull(datoFaltante(con(mapOf("nombre" to "Ana", "dni" to "1"), mapOf("nombre" to ""))))
    }

    @Test
    fun `cada actividad necesita un dia dentro del viaje`() {
        fun con(vararg fechas: String) = mapOf<String, Any>(
            "checkin" to "2026-12-28", "checkout" to "2026-12-30",
            "servicios" to fechas.map { mapOf("title" to "Tour", "fecha" to it) },
            "pasajeros" to listOf(mapOf("nombre" to "Ana", "dni" to "1"))
        )
        assertNull(datoFaltante(con("2026-12-28", "2026-12-30")))
        assertEquals(DatoFaltante.FECHA, datoFaltante(con("2026-12-28", "")))
        assertEquals(DatoFaltante.FECHA, datoFaltante(con("2027-01-05")))
        assertEquals(DatoFaltante.FECHA, datoFaltante(con("2026-12-28") - "servicios" + ("servicios" to listOf(mapOf("title" to "Tour")))))
    }

    @Test
    fun `el dia y la hora de la actividad se leen juntos`() {
        assertEquals("28\u00A0dic\u00A0·\u00A021:00", cuandoEs(mapOf("fecha" to "2026-12-28", "horario" to "21:00"), "es"))
        assertEquals("Dec\u00A028", cuandoEs(mapOf("fecha" to "2026-12-28"), "en"))
        assertNull(cuandoEs(mapOf("horario" to "21:00"), "es"))
    }

    @Test
    fun `una reserva sin pagar con fecha pasada esta vencida`() {
        fun con(estado: String, checkout: String) = mapOf<String, Any>("estado" to estado, "checkout" to checkout)
        assertTrue(reservaVencida(con("confirmada", "2026-12-20"), hoy))
        assertFalse(reservaVencida(con("confirmada", "2026-12-21"), hoy))
        assertFalse(reservaVencida(con("pagada", "2026-12-20"), hoy))
        assertFalse(reservaVencida(con("cancelada", "2026-12-20"), hoy))
    }

    @Test
    fun `las fechas del servicio no se corren por el huso horario`() {
        val antes = java.util.TimeZone.getDefault()
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/Argentina/Buenos_Aires"))
        try {
            assertEquals("2027-01-31", isoUtc(java.util.Date(1801353600000L)))
        } finally {
            java.util.TimeZone.setDefault(antes)
        }
    }
}
