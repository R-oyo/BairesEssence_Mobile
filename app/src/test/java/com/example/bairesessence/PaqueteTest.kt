package com.example.bairesessence

import com.example.bairesessence.core.ui.screens.carrito.CarritoViewModel
import com.example.bairesessence.data.model.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Los mismos casos que tests/paquetes.test.mjs de la web: las dos tienen que dar lo mismo. */
class PaqueteTest {

    private fun servicio(id: String, duracion: String, desde: String?, hasta: String?, categoria: String = "", precio: Double = 1000.0, ultimoDia: String? = null) =
        Servicio(id = id, duracion = duracion, categoria = categoria, precio = precio,
            oferta = Oferta(horaDesde = desde, horaHasta = hasta, hasta = ultimoDia))

    private val paquete = Paquete(id = "p", nombre = "Clásico", nombre_en = "Classic", servicios = listOf("a", "b"), descuento = 10)

    @Test
    fun `el descuento vale solo con el paquete completo`() {
        val servicios = listOf(
            mapOf("id" to "a", "price" to "7500", "personas" to 2L), mapOf("id" to "b", "price" to 9995.0), mapOf("id" to "c", "price" to 100L)
        )
        assertEquals(6750.0 * 2 + 8996 + 100, totalDe(servicios, paquete), 0.0)
        assertEquals(10095.0, totalDe(servicios.drop(1), paquete), 0.0)
        assertEquals(25095.0, totalDe(servicios, null), 0.0)
    }

    @Test
    fun `el carrito aplica el descuento y lo pierde al quitar una actividad`() {
        val vm = CarritoViewModel()
        val a = servicio("a", "", null, null, precio = 7500.0).paraCarrito(2)
        val b = servicio("b", "", null, null, precio = 9995.0).paraCarrito()
        vm.agregarItem(servicio("c", "", null, null, precio = 100.0).paraCarrito())
        vm.agregarItem(a.copy(personas = 9))
        vm.agregarPaquete(paquete, listOf(a, b))
        assertEquals(listOf("a", "b", "c"), vm.state.value.items.map { it.servicioId })
        assertEquals(22596.0, vm.total, 0.0)
        assertEquals(2499.0, vm.state.value.ahorro, 0.0)
        vm.quitarItem("c")
        assertEquals("p", vm.state.value.paquete?.id)
        vm.quitarItem("b")
        assertNull(vm.state.value.paquete)
        assertEquals(15000.0, vm.total, 0.0)
    }

    @Test
    fun `entiende las duraciones del catalogo`() {
        assertEquals(listOf(2.0, 2.5, 8.0, 10.0, 1.0), listOf("2 horas", "2.5 horas", "4-8 horas", "Todo el día", "Variable").map(::horasDe))
    }

    @Test
    fun `la agenda no pisa actividades y aprovecha los dias`() {
        val servicios = listOf(
            servicio("noche", "2 horas", "20:00", "21:30"), servicio("dia", "Todo el día", "08:00", "09:00"),
            servicio("tarde", "3 horas", "10:00", "17:00"), servicio("traslado", "Variable", "00:00", "23:30", "Traslados")
        )
        assertEquals(
            mapOf("dia" to Turno("2099-03-01", "08:00"), "tarde" to Turno("2099-03-02", "10:00"),
                "noche" to Turno("2099-03-02", "20:00"), "traslado" to Turno("2099-03-01", "19:00")),
            armarAgenda(servicios, "2099-03-01", "2099-03-02")
        )
        assertEquals(2, diasNecesarios(servicios))
    }

    @Test
    fun `lo que no entra queda sin dia para elegirlo a mano`() {
        val agenda = armarAgenda(listOf(
            servicio("a", "Todo el día", "08:00", "09:00"), servicio("b", "Todo el día", "08:00", "08:30"), servicio("c", "2 horas", null, null)
        ), "2099-03-01", "2099-03-01")
        assertEquals(mapOf("b" to Turno("2099-03-01", "08:00"), "a" to Turno(), "c" to Turno("2099-03-01")), agenda)
        assertEquals(Turno(), armarAgenda(listOf(servicio("v", "1 hora", "10:00", "11:00", ultimoDia = "2098-01-01")), "2099-03-01", "2099-03-02")["v"])
    }

    @Test
    fun `lee el paquete guardado en la reserva`() {
        assertEquals(paquete, paqueteDe(mapOf("paquete" to paquete.paraReserva() + ("descuento" to 10L))))
        assertNull(paqueteDe(emptyMap()))
    }

    @Test
    fun `las reservas que se cruzan son un viaje`() {
        fun r(id: String, desde: String, hasta: String, estado: String = "pendiente", servicios: List<Map<String, String>> = emptyList()) =
            mapOf<String, Any>("id" to id, "checkin" to desde, "checkout" to hasta, "estado" to estado, "servicios" to servicios)
        val viajes = agruparPorViaje(listOf(
            r("b", "2026-12-28", "2026-12-30", servicios = listOf(mapOf("id" to "x", "fecha" to "2026-12-29", "horario" to "21:00"), mapOf("id" to "y"))),
            r("c", "2026-12-30", "2027-01-02", servicios = listOf(mapOf("id" to "z", "fecha" to "2026-12-29", "horario" to "11:00"))),
            r("a", "2026-12-22", "2026-12-24"), r("d", "2026-12-22", "2026-12-24", "cancelada"),
            r("e", "03/01/2026", ""), r("vieja", "2026-01-01", "2026-01-03")
        ), hoy = "2026-12-22")
        assertEquals(listOf("a", "b", "vieja"), viajes.map { it.id })
        assertEquals("2026-12-28" to "2027-01-02", viajes[1].checkin to viajes[1].checkout)
        assertEquals(listOf("2026-12-29" to listOf("z", "x"), "" to listOf("y")),
            viajes[1].agenda.map { (dia, lista) -> dia to lista.map { it.servicio["id"] } })
    }

    @Test
    fun `el titular se completa con el perfil sin pisar lo cargado`() {
        val perfil = Viajero("30111222", "1990-05-01")
        assertEquals(mapOf("nombre" to "Ana", "dni" to "30111222", "fechaNacimiento" to "1990-05-01"), completarTitular(null, "Ana", perfil))
        assertEquals("999", completarTitular(mapOf("nombre" to "", "dni" to "999"), "Ana", perfil)["dni"])
        assertEquals("1990-05-01", fechaIso(" 1/5/1990"))
        assertEquals("01/05/1990", fechaEscrita("1990-05-01"))
        assertNull(fechaIso("31/02/1990"))
        assertNull(fechaIso("mayo"))
    }
}
