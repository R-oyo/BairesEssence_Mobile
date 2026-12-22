package com.example.bairesessence.core.ui.screens.home

import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import com.example.bairesessence.R
import com.example.bairesessence.core.idioma.texto
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.bairesessence.core.navigation.Screen
import com.example.bairesessence.core.ui.screens.carrito.CarritoViewModel
import com.example.bairesessence.core.ui.components.DiaYHorario
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.firebase.CupoInsuficienteException
import com.example.bairesessence.data.firebase.FirestoreRepository
import com.example.bairesessence.core.ui.screens.reservas.pesos
import com.example.bairesessence.data.model.Viajero
import com.example.bairesessence.data.model.rangoLegible
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

@Composable
fun CarritoPanel(carritoVm: CarritoViewModel, navController: NavController, onClose: () -> Unit) {
    val state by carritoVm.state.collectAsState()
    val scope = rememberCoroutineScope()
    var guardando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val user = FirebaseAuth.getInstance().currentUser

    var paso by remember { mutableStateOf(0) }
    var viajaSolo by remember { mutableStateOf(state.items.all { it.personas == 1 }) }
    var compNombres by remember { mutableStateOf(listOf("")) }
    var comentario by remember { mutableStateOf("") }
    var compDnis    by remember { mutableStateOf(listOf("")) }

    AlertDialog(
        onDismissRequest = onClose,
        containerColor = BESurface,
        title = {
            if (paso == 0) {
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.mi_carrito), style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold, color = BETextPrimary)
                    if (state.items.isNotEmpty())
                        TextButton(onClick = { carritoVm.limpiar() }) { Text(stringResource(R.string.vaciar), color = BEError) }
                }
            } else {
                Text(stringResource(R.string.grupo_de_viaje), style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, color = BETextPrimary)
            }
        },
        text = {
            Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                if (paso == 0) {
                    if (state.items.isEmpty()) {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Luggage, contentDescription = null, tint = BETextMuted, modifier = Modifier.size(48.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(stringResource(R.string.tu_carrito_esta_vacio), color = BETextSecond,
                                    style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    } else {
                        if (state.checkin.isNotBlank()) {
                            Surface(shape = RoundedCornerShape(8.dp), color = BEPrimary.copy(0.08f)) {
                                Text(rangoLegible(state.checkin, state.checkout, stringResource(R.string.codigo_idioma)),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.bodySmall, color = BEPrimaryDark,
                                    fontWeight = FontWeight.Medium)
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                        state.paquete?.let { p ->
                            Surface(Modifier.fillMaxWidth().padding(bottom = 8.dp), shape = RoundedCornerShape(10.dp), color = BEExitoFondo) {
                                Text(p.nombre(stringResource(R.string.codigo_idioma)) + " · " +
                                    stringResource(R.string.n_de_descuento, p.descuento) + ". " + stringResource(R.string.si_quitas_una_se_pierde),
                                    Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = BEExitoTexto)
                            }
                        }
                        state.items.forEach { item ->
                            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = BESurfaceVar)) {
                                // Dos renglones: con los botones de 48 dp en uno solo no entra el título
                                Column(Modifier.fillMaxWidth().padding(start = 12.dp, bottom = 4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(item.titulo(stringResource(R.string.codigo_idioma)), style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                            color = BETextPrimary, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { carritoVm.quitarItem(item.servicioId); error = null }) {
                                            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.quitar_del_carrito), tint = BEError, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(if (item.precio > 0) state.precios.getValue(item.servicioId).let { "${pesos(it)} × ${item.personas} = ${pesos(it * item.personas)}" } else "",
                                            style = MaterialTheme.typography.bodySmall, color = BEPrimary, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { carritoVm.actualizarPersonas(item.servicioId, item.personas - 1) }) {
                                            Text("−", color = BEPrimary, fontWeight = FontWeight.Bold)
                                        }
                                        Text("${item.personas}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        IconButton(onClick = { carritoVm.actualizarPersonas(item.servicioId, item.personas + 1) }) {
                                            Text("+", color = BEPrimary, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    Column(Modifier.padding(end = 12.dp, bottom = 8.dp)) {
                                        DiaYHorario(
                                            item.servicioId, item.oferta, state.checkin, state.checkout,
                                            fecha = item.diaPara(state.checkin, state.checkout),
                                            horario = item.horarioElegido, personas = item.personas,
                                            onFecha = { carritoVm.elegirDia(item.servicioId, it); error = null },
                                            onHorario = { carritoVm.elegirHorario(item.servicioId, it); error = null }
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        HorizontalDivider(color = BEBorder)
                        Spacer(Modifier.height(8.dp))
                        if (state.ahorro > 0) Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.descuento_del_paquete), style = MaterialTheme.typography.bodySmall, color = BEExitoTexto)
                            Text("−" + pesos(state.ahorro), style = MaterialTheme.typography.bodySmall, color = BEExitoTexto)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.total_estimado), style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold, color = BETextPrimary)
                            Text(pesos(state.total),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold, color = BEPrimary)
                        }
                        error?.let {
                            Spacer(Modifier.height(4.dp))
                            Text(it, color = BEError, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                } else {
                    // ── Paso 1: grupo de viaje
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(selected = viajaSolo, role = Role.RadioButton) { viajaSolo = true }) {
                            RadioButton(selected = viajaSolo, onClick = null, modifier = Modifier.padding(end = 12.dp),
                                colors = RadioButtonDefaults.colors(selectedColor = BEPrimary))
                            Text(stringResource(R.string.viajo_solo_a), style = MaterialTheme.typography.bodyMedium, color = BETextPrimary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .selectable(selected = !viajaSolo, role = Role.RadioButton) { viajaSolo = false }) {
                            RadioButton(selected = !viajaSolo, onClick = null, modifier = Modifier.padding(end = 12.dp),
                                colors = RadioButtonDefaults.colors(selectedColor = BEPrimary))
                            Text(stringResource(R.string.viajo_con_acompanantes), style = MaterialTheme.typography.bodyMedium, color = BETextPrimary)
                        }
                        if (!viajaSolo) {
                            HorizontalDivider(color = BEBorder)
                            compNombres.forEachIndexed { i, nombre ->
                                Text(stringResource(R.string.acompanante_n, i + 1),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BETextMuted, fontWeight = FontWeight.SemiBold)
                                OutlinedTextField(
                                    value = nombre,
                                    onValueChange = { v ->
                                        compNombres = compNombres.toMutableList().also { it[i] = v }
                                    },
                                    label = { Text(stringResource(R.string.nombre_completo)) }, singleLine = true,
                                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder)
                                )
                                OutlinedTextField(
                                    value = compDnis.getOrElse(i) { "" },
                                    onValueChange = { v ->
                                        compDnis = compDnis.toMutableList().also { it[i] = v }
                                    },
                                    label = { Text(stringResource(R.string.dni_pasaporte)) }, singleLine = true,
                                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder)
                                )
                                if (compNombres.size > 1) {
                                    TextButton(
                                        onClick = {
                                            compNombres = compNombres.toMutableList().also { it.removeAt(i) }
                                            compDnis    = compDnis.toMutableList().also { it.removeAt(i) }
                                        },
                                        colors = ButtonDefaults.textButtonColors(contentColor = BEError)
                                    ) { Text(stringResource(R.string.quitar), style = MaterialTheme.typography.bodySmall) }
                                }
                            }
                            TextButton(
                                onClick = { compNombres = compNombres + ""; compDnis = compDnis + "" },
                                colors = ButtonDefaults.textButtonColors(contentColor = BEPrimary)
                            ) { Text(stringResource(R.string.agregar_otro_acompanante)) }
                        }
                        OutlinedTextField(
                            value = comentario,
                            onValueChange = { if (it.length <= 500) comentario = it },
                            label = { Text(stringResource(R.string.comentario_opcional)) },
                            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                            maxLines = 3,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder)
                        )
                        error?.let {
                            Text(it, color = BEError, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (paso == 0) {
                if (state.items.isNotEmpty()) {
                    Button(
                        onClick = {
                            when {
                                user == null -> error = texto(R.string.error_inicia_sesion)
                                state.checkin.isBlank() -> error = texto(R.string.agrega_las_fechas_de_viaje_antes)
                                // Mismo control que la web antes de reservar
                                carritoVm.fueraDeFecha().isNotEmpty() -> error = texto(
                                    R.string.no_disponible_en_tus_fechas,
                                    carritoVm.fueraDeFecha().joinToString(", ") { it.titulo(texto(R.string.codigo_idioma)) })
                                carritoVm.faltaElegir() -> error = texto(R.string.elegi_dia_y_horario)
                                else -> { error = null; viajaSolo = state.items.all { it.personas == 1 }; paso = 1 }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)
                    ) { Text(stringResource(R.string.continuar), color = Color.White, fontWeight = FontWeight.Bold) }
                }
            } else {
                Button(
                    onClick = {
                        guardando = true; error = null
                        val acompMap = if (viajaSolo) emptyList() else
                            compNombres.mapIndexed { i, nombre ->
                                mapOf("nombre" to nombre.trim(), "dni" to compDnis.getOrElse(i) { "" }.trim())
                            }.filter { (it["nombre"] as? String).orEmpty().isNotBlank() }
                        scope.launch {
                            val yaReservados = try {
                                FirestoreRepository.checkServiciosYaReservados(
                                    user!!.uid, state.items.map { it.servicioId }
                                )
                            } catch (e: Exception) {
                                error = texto(R.string.no_se_pudo_completar_la_reserva)
                                guardando = false
                                return@launch
                            }
                            if (yaReservados.isNotEmpty()) {
                                val nombres = state.items.filter { it.servicioId in yaReservados }
                                    .joinToString(", ") { it.titulo(texto(R.string.codigo_idioma)) }
                                error = texto(R.string.ya_reservado, nombres)
                                guardando = false
                                return@launch
                            }
                            val serviciosMap = state.items.map { it2 ->
                                mapOf("id" to it2.servicioId, "title" to it2.title, "image" to it2.image,
                                    "price" to it2.precio, "personas" to it2.personas,
                                    "lat" to it2.lat, "lng" to it2.lng,
                                    "fecha" to it2.diaPara(state.checkin, state.checkout)) +
                                    if (it2.horarioElegido.isBlank()) emptyMap() else mapOf("horario" to it2.horarioElegido)
                            }
                            runCatching {
                                FirestoreRepository.crearReserva(
                                    userId = user!!.uid, userEmail = user.email ?: "",
                                    fullname = FirestoreRepository.nombreDe(user),
                                    checkin = state.checkin, checkout = state.checkout,
                                    servicios = serviciosMap,
                                    personas = state.items.sumOf { it2 -> it2.personas },
                                    total = carritoVm.total,
                                    acompanantes = acompMap,
                                    comentario = comentario,
                                    idioma = texto(R.string.codigo_idioma),
                                    // Sin los datos del perfil se reserva igual: se piden después
                                    viajero = runCatching { FirestoreRepository.fetchViajero(user.uid) }.getOrDefault(Viajero()),
                                    paquete = state.paquete
                                )
                            }.onSuccess {
                                guardando = false
                                carritoVm.reservaHecha(); onClose()
                                navController.navigate(Screen.ReservaExitosa.route)
                            }.onFailure { e ->
                                guardando = false
                                error = if (e is CupoInsuficienteException)
                                    texto(R.string.sin_cupo_para, e.titulo)
                                else texto(R.string.no_se_pudo_completar_la_reserva)
                            }
                        }
                    },
                    enabled = !guardando,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)
                ) {
                    if (guardando) CircularProgressIndicator(color = Color.White,
                        modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text(stringResource(R.string.confirmar_reserva), color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            if (paso == 0) {
                TextButton(onClick = onClose) { Text(stringResource(R.string.cerrar), color = BETextSecond) }
            } else {
                TextButton(onClick = { paso = 0; error = null }) { Text(stringResource(R.string.volver), color = BETextSecond) }
            }
        }
    )
}
