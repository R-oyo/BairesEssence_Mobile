package com.example.bairesessence.core.ui.screens.carrito

import androidx.lifecycle.ViewModel
import com.example.bairesessence.data.model.ItemCarrito
import com.example.bairesessence.data.model.Paquete
import com.example.bairesessence.data.model.ResumenReserva
import com.example.bairesessence.data.model.completoEn
import com.example.bairesessence.data.model.preciosFinales
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CarritoState(
    val items: List<ItemCarrito> = emptyList(),
    val checkin: String = "",
    val checkout: String = "",
    val paquete: Paquete? = null // hay uno por reserva
) {
    /** Precio por persona de cada experiencia, con el descuento del paquete. */
    val precios: Map<String, Double> get() = preciosFinales(items.associate { it.servicioId to it.precio }, paquete)
    val total: Double get() = precios.let { p -> items.sumOf { p.getValue(it.servicioId) * it.personas } }
    val ahorro: Double get() = items.sumOf { it.subtotal } - total
}

class CarritoViewModel : ViewModel() {

    private val _state = MutableStateFlow(CarritoState())
    val state: StateFlow<CarritoState> = _state.asStateFlow()

    /** Lo último que se reservó; lo muestra la pantalla de éxito. */
    var ultimaReserva: ResumenReserva? = null
        private set

    fun setFechas(checkin: String, checkout: String) {
        _state.update { it.copy(checkin = checkin, checkout = checkout) }
    }

    fun agregarItem(item: ItemCarrito) {
        _state.update { s ->
            if (s.items.any { it.servicioId == item.servicioId }) s
            else s.copy(items = s.items + item)
        }
    }

    /** Si ya había otro paquete, lo cambia; las actividades sueltas quedan. */
    fun agregarPaquete(paquete: Paquete, items: List<ItemCarrito>) {
        _state.update { s ->
            val salen = s.paquete?.servicios.orEmpty() + paquete.servicios
            s.copy(paquete = paquete, items = items + s.items.filter { it.servicioId !in salen })
        }
    }

    /** Sin una de sus actividades, el paquete pierde el descuento. */
    fun quitarItem(servicioId: String) {
        _state.update { s ->
            val items = s.items.filter { it.servicioId != servicioId }
            s.copy(items = items, paquete = s.paquete?.takeIf { it.completoEn(items.map(ItemCarrito::servicioId)) })
        }
    }

    fun actualizarPersonas(servicioId: String, personas: Int) {
        cambiar(servicioId) { it.copy(personas = personas.coerceAtLeast(1)) }
    }

    fun estaEnCarrito(servicioId: String) = _state.value.items.any { it.servicioId == servicioId }

    /** Experiencias del carrito que no se ofrecen en las fechas elegidas. */
    fun fueraDeFecha(): List<ItemCarrito> = _state.value.run {
        if (checkin.isBlank()) emptyList()
        else items.filter { it.oferta.diasPosibles(checkin, checkout) == null }
    }

    /** Falta elegir el día o el horario de alguna actividad. */
    fun faltaElegir(): Boolean = _state.value.run { items.any { !it.listo(checkin, checkout) } }

    fun elegirDia(servicioId: String, fecha: String) = cambiar(servicioId) { it.copy(fecha = fecha) }
    fun elegirHorario(servicioId: String, horario: String) = cambiar(servicioId) { it.copy(horario = horario) }

    private fun cambiar(servicioId: String, cambio: (ItemCarrito) -> ItemCarrito) =
        _state.update { s -> s.copy(items = s.items.map { if (it.servicioId == servicioId) cambio(it) else it }) }

    /** Vacía el carrito después de reservar y guarda el resumen. */
    fun reservaHecha() {
        val s = _state.value
        ultimaReserva = ResumenReserva(s.items, s.checkin, s.checkout)
        limpiar()
    }

    fun limpiar() { _state.update { it.copy(items = emptyList(), paquete = null) } }

    val total: Double get() = _state.value.total
}
