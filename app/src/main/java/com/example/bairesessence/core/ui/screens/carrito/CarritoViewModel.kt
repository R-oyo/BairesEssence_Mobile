package com.example.bairesessence.core.ui.screens.carrito

import androidx.lifecycle.ViewModel
import com.example.bairesessence.data.model.ItemCarrito
import com.example.bairesessence.data.model.ResumenReserva
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class CarritoState(
    val items: List<ItemCarrito> = emptyList(),
    val checkin: String = "",
    val checkout: String = ""
)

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

    fun quitarItem(servicioId: String) {
        _state.update { it.copy(items = it.items.filter { i -> i.servicioId != servicioId }) }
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

    fun limpiar() { _state.update { it.copy(items = emptyList()) } }

    val total: Double get() = _state.value.items.sumOf { it.subtotal }
}
