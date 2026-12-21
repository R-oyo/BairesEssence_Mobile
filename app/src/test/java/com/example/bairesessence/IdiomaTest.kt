package com.example.bairesessence

import com.example.bairesessence.core.idioma.Idioma
import com.example.bairesessence.core.ui.components.etiquetaEstado
import com.example.bairesessence.data.model.Servicio
import org.junit.Assert.assertEquals
import org.junit.Test

class IdiomaTest {

    @Test
    fun `solo el espanol queda en espanol, el resto va en ingles`() {
        assertEquals("es", Idioma.normalizar("es"))
        assertEquals("es", Idioma.normalizar("es-AR"))
        assertEquals("en", Idioma.normalizar("en"))
        assertEquals("en", Idioma.normalizar("pt"))
        assertEquals("en", Idioma.normalizar(null))
    }

    @Test
    fun `un servicio sin traduccion se muestra en espanol`() {
        val s = Servicio(title = "Paseo", title_en = "Tour", description = "Largo")
        assertEquals("Tour", s.titulo("en"))
        assertEquals("Paseo", s.titulo("es"))
        assertEquals("Largo", s.descripcion("en"))
    }

    @Test
    fun `el aviso de cuota del traductor no se muestra como titulo`() {
        val s = Servicio(title = "Paseo", title_en = "MYMEMORY WARNING: YOU USED ALL AVAILABLE FREE TRANSLATIONS")
        assertEquals("Paseo", s.titulo("en"))
    }

    @Test
    fun `un estado desconocido se muestra como pendiente`() {
        assertEquals(R.string.confirmada, etiquetaEstado("confirmada"))
        assertEquals(R.string.pendiente, etiquetaEstado("otro"))
    }
}
