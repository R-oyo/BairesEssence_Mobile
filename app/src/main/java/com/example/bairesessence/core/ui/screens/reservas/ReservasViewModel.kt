package com.example.bairesessence.core.ui.screens.reservas

import com.example.bairesessence.R
import com.example.bairesessence.core.idioma.texto
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.bairesessence.data.firebase.CupoInsuficienteException
import com.example.bairesessence.data.firebase.FirestoreRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ReservasViewModel : ViewModel() {

    private val _reservas = MutableStateFlow<List<Map<String, Any>>>(emptyList())
    val reservas: StateFlow<List<Map<String, Any>>> = _reservas.asStateFlow()

    private val _cargando = MutableStateFlow(true)
    val cargando: StateFlow<Boolean> = _cargando.asStateFlow()

    private val _fetchError = MutableStateFlow(false)
    val fetchError: StateFlow<Boolean> = _fetchError.asStateFlow()

    private val _mutacionError = MutableStateFlow<String?>(null)
    val mutacionError: StateFlow<String?> = _mutacionError.asStateFlow()

    fun clearMutacionError() { _mutacionError.value = null }

    private var currentUserId: String? = null

    fun cargar(uid: String) {
        currentUserId = uid
        viewModelScope.launch {
            // Al volver del detalle se actualiza sin tapar la lista
            _cargando.value = _reservas.value.isEmpty()
            _fetchError.value = false
            try {
                _reservas.value = FirestoreRepository.fetchReservasByUser(uid)
            } catch (e: Exception) {
                _fetchError.value = true
            }
            _cargando.value = false
        }
    }

    fun actualizarPasajeros(reservaId: String, serviciosActualizados: List<Map<String, Any>>, nuevoTotal: Double) {
        viewModelScope.launch {
            runCatching {
                FirestoreRepository.actualizarPasajeros(reservaId, serviciosActualizados, nuevoTotal)
            }.onSuccess {
                _reservas.update { lista ->
                    lista.map { r ->
                        if (r["id"] == reservaId) {
                            r.toMutableMap().apply {
                                put("servicios", serviciosActualizados)
                                put("total", nuevoTotal)
                            }
                        } else r
                    }
                }
            }.onFailure {
                _mutacionError.value = if (it is CupoInsuficienteException) texto(R.string.sin_cupo_para, it.titulo)
                    else texto(R.string.no_se_pudieron_actualizar_los_pasajeros)
            }
        }
    }

    fun cancelarReserva(reservaId: String) {
        viewModelScope.launch {
            runCatching { FirestoreRepository.cancelarReserva(reservaId) }
                .onSuccess {
                    _reservas.update { lista ->
                        lista.map { r ->
                            if (r["id"] == reservaId) r.toMutableMap().apply { put("estado", "cancelada") } else r
                        }
                    }
                }
                .onFailure { _mutacionError.value = texto(R.string.no_se_pudo_cancelar_la_reserva) }
        }
    }

    fun actualizarPasajerosNombrados(reservaId: String, pasajeros: List<Map<String, Any>>) {
        viewModelScope.launch {
            runCatching { FirestoreRepository.actualizarListaPasajeros(reservaId, pasajeros) }
                .onSuccess {
                    _reservas.update { lista ->
                        lista.map { r ->
                            if (r["id"] == reservaId) r.toMutableMap().apply { put("pasajeros", pasajeros) } else r
                        }
                    }
                }
                .onFailure { _mutacionError.value = texto(R.string.no_se_pudieron_guardar_los_pasajeros) }
        }
    }

    fun confirmarReserva(reservaId: String) {
        viewModelScope.launch {
            runCatching { FirestoreRepository.confirmarReservaPorUsuario(reservaId) }
                .onSuccess {
                    _reservas.update { lista ->
                        lista.map { r ->
                            if (r["id"] == reservaId) r.toMutableMap().apply {
                                put("estado", "confirmada_usuario")
                                put("confirmadoPorUsuario", true)
                            } else r
                        }
                    }
                }
                .onFailure { _mutacionError.value = texto(R.string.no_se_pudo_confirmar_la_reserva) }
        }
    }

    fun actualizarFechas(reservaId: String, checkin: String, checkout: String) {
        viewModelScope.launch {
            runCatching { FirestoreRepository.actualizarFechasReserva(reservaId, checkin, checkout) }
                .onSuccess {
                    _reservas.update { lista ->
                        lista.map { r ->
                            if (r["id"] == reservaId) r.toMutableMap().apply {
                                put("checkin", checkin); put("checkout", checkout)
                            } else r
                        }
                    }
                }
                .onFailure { _mutacionError.value = texto(R.string.no_se_pudieron_actualizar_las_fechas) }
        }
    }
}
