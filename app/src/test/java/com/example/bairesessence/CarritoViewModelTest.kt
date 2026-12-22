package com.example.bairesessence

import com.example.bairesessence.core.ui.screens.carrito.CarritoViewModel
import com.example.bairesessence.data.model.ItemCarrito
import com.example.bairesessence.data.model.Servicio
import com.example.bairesessence.data.model.paraCarrito
import com.example.bairesessence.data.model.Oferta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarritoViewModelTest {

    private fun item(id: String, precio: Double, personas: Int = 1) =
        ItemCarrito(servicioId = id, title = "Servicio $id", image = "", precio = precio, personas = personas)

    @Test
    fun `el total suma precio por personas de cada item`() {
        val vm = CarritoViewModel()
        vm.agregarItem(item("a", 1000.0, personas = 2))
        vm.agregarItem(item("b", 500.0))
        assertEquals(2500.0, vm.total, 0.0)
    }

    @Test
    fun `el mismo servicio no se agrega dos veces`() {
        val vm = CarritoViewModel()
        vm.agregarItem(item("a", 1000.0))
        vm.agregarItem(item("a", 9999.0, personas = 5))
        assertEquals(1, vm.state.value.items.size)
        assertEquals(1000.0, vm.total, 0.0)
    }

    @Test
    fun `cambiar personas recalcula el total y nunca baja de una`() {
        val vm = CarritoViewModel()
        vm.agregarItem(item("a", 1000.0))
        vm.actualizarPersonas("a", 3)
        assertEquals(3000.0, vm.total, 0.0)
        vm.actualizarPersonas("a", 0)
        assertEquals(1, vm.state.value.items.single().personas)
        vm.actualizarPersonas("a", -4)
        assertEquals(1000.0, vm.total, 0.0)
    }

    @Test
    fun `quitar un item lo saca del carrito y del total`() {
        val vm = CarritoViewModel()
        vm.agregarItem(item("a", 1000.0))
        vm.agregarItem(item("b", 500.0))
        vm.quitarItem("a")
        assertFalse(vm.estaEnCarrito("a"))
        assertTrue(vm.estaEnCarrito("b"))
        assertEquals(500.0, vm.total, 0.0)
    }

    @Test
    fun `limpiar vacia los items pero conserva las fechas`() {
        val vm = CarritoViewModel()
        vm.setFechas("2026-12-01", "2026-12-05")
        vm.agregarItem(item("a", 1000.0))
        vm.limpiar()
        assertTrue(vm.state.value.items.isEmpty())
        assertEquals(0.0, vm.total, 0.0)
        assertEquals("2026-12-01", vm.state.value.checkin)
        assertEquals("2026-12-05", vm.state.value.checkout)
    }

    @Test
    fun `avisa que experiencias no se ofrecen en las fechas del viaje`() {
        val vm = CarritoViewModel()
        vm.agregarItem(item("libre", 1000.0))
        vm.agregarItem(item("enero", 1000.0).copy(oferta = Oferta(desde = "2099-01-01", hasta = "2099-01-31")))
        assertTrue(vm.fueraDeFecha().isEmpty())
        vm.setFechas("2098-12-26", "2098-12-28")
        assertEquals(listOf("enero"), vm.fueraDeFecha().map { it.servicioId })
        vm.setFechas("2098-12-30", "2099-01-01")
        assertTrue(vm.fueraDeFecha().isEmpty())
    }

    @Test
    fun `no deja seguir sin el dia y el horario de cada actividad`() {
        val vm = CarritoViewModel()
        vm.agregarItem(item("a", 1000.0).copy(oferta = Oferta(horaDesde = "20:00", horaHasta = "21:00")))
        vm.setFechas("2099-03-10", "2099-03-12")
        assertTrue(vm.faltaElegir())
        vm.elegirDia("a", "2099-03-11")
        assertTrue(vm.faltaElegir())
        vm.elegirHorario("a", "20:30")
        assertFalse(vm.faltaElegir())
        vm.setFechas("2099-04-01", "2099-04-03") // el día elegido quedó fuera del viaje
        assertTrue(vm.faltaElegir())
    }

    @Test
    fun `el subtotal se muestra con separador de miles`() {
        assertEquals("$3.000", item("a", 1500.0, personas = 2).subtotalFormateado)
    }

    @Test
    fun `al reservar se vacia el carrito y queda el resumen`() {
        val vm = CarritoViewModel()
        vm.setFechas("2026-12-01", "2026-12-05")
        vm.agregarItem(item("a", 1000.0, personas = 2))
        vm.reservaHecha()
        assertTrue(vm.state.value.items.isEmpty())
        assertEquals("a", vm.ultimaReserva?.items?.single()?.servicioId)
        assertEquals("2026-12-05", vm.ultimaReserva?.checkout)
    }

    @Test
    fun `el carrito muestra el titulo en ingles y la reserva guarda el original`() {
        val item = Servicio(id = "s1", title = "Safari Urbano", title_en = "Urban Safari").paraCarrito()
        assertEquals("Urban Safari", item.titulo("en"))
        assertEquals("Safari Urbano", item.titulo("es"))
        assertEquals("Safari Urbano", item.title)
        assertEquals("Barracas", Servicio(id = "s2", title = "Barracas").paraCarrito().titulo("en"))
    }
}
