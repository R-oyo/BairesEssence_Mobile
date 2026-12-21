package com.example.bairesessence

import com.example.bairesessence.data.model.Servicio
import com.example.bairesessence.data.model.linkWhatsapp
import com.example.bairesessence.data.model.reservaTerminada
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
    fun `los cupos disponibles salen de cupoActual o del maximo`() {
        assertEquals(3, Servicio(cupoMaximo = 10, cupoActual = 3).cuposDisponibles)
        assertEquals(10, Servicio(cupoMaximo = 10).cuposDisponibles)
        assertNull(Servicio().cuposDisponibles)
    }
}
