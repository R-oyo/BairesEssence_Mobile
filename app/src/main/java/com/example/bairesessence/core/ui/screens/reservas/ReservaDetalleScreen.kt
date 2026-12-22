package com.example.bairesessence.core.ui.screens.reservas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.example.bairesessence.R
import com.example.bairesessence.core.ui.components.DateRangePickerDialog
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.model.DatoFaltante
import com.example.bairesessence.data.model.Viajero
import com.example.bairesessence.data.model.completarTitular
import com.example.bairesessence.data.model.cuandoEs
import com.example.bairesessence.data.model.datoFaltante
import com.example.bairesessence.data.model.datoFaltanteDelTitular
import com.example.bairesessence.data.model.paqueteDe
import com.example.bairesessence.data.model.rangoLegible
import com.example.bairesessence.data.model.reservaVencida
import com.example.bairesessence.data.model.totalDe
import com.google.firebase.auth.FirebaseAuth

private enum class Dialogo { FECHAS, EXPERIENCIAS, PASAJEROS, CONFIRMAR, CANCELAR, RESENA }

/** Todo lo de una reserva: en qué paso está, sus datos y la acción que sigue. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReservaDetalleScreen(navController: NavController, reservaId: String) {
    val user = FirebaseAuth.getInstance().currentUser
    val vm: ReservasViewModel = viewModel()
    val reservas by vm.reservas.collectAsState()
    val cargando by vm.cargando.collectAsState()
    val mutacionError by vm.mutacionError.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val viajero by vm.viajero.collectAsState()
    val avisoVm by vm.aviso.collectAsState()
    var dialogo by remember { mutableStateOf<Dialogo?>(null) }

    LaunchedEffect(user?.uid) { user?.uid?.let(vm::cargar) }
    LaunchedEffect(mutacionError) {
        mutacionError?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearMutacionError()
        }
    }

    LaunchedEffect(avisoVm) {
        avisoVm?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearAviso()
        }
    }

    val reserva = reservas.firstOrNull { it["id"] == reservaId }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(reserva?.let { tituloDe(it.servicios()) } ?: stringResource(R.string.reserva),
                        fontWeight = FontWeight.SemiBold, color = Color.White,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.volver), tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BEDark)
            )
        },
        bottomBar = {
            if (reserva != null) AccionPrincipal(
                reserva,
                onDialogo = { dialogo = it },
                onPagar = { navController.navigate("pago_detalle/$reservaId") }
            )
        },
        containerColor = BEBackground
    ) { innerPadding ->
        if (reserva == null) {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                if (cargando) CircularProgressIndicator(color = BEPrimary)
                else Text(stringResource(R.string.error_al_cargar_reservas), color = BETextSecond)
            }
            return@Scaffold
        }
        val estado = reserva["estado"] as? String ?: "pendiente"
        val editable = estado == "pendiente"
        Column(
            Modifier.fillMaxSize().padding(innerPadding).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (estado == "cancelada") AvisoEstado(reserva, Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
            else {
                Pasos(estado)
                if (estado == "confirmada_usuario" || estado == "confirmada" || reservaVencida(reserva))
                    AvisoEstado(reserva, Modifier.padding(horizontal = 16.dp))
            }

            Column(Modifier.fillMaxWidth().background(BESurface)) {
                Text(stringResource(R.string.tus_datos), Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 10.dp),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BETextPrimary)
                FilaDato(
                    stringResource(R.string.fechas),
                    rangoLegible(reserva["checkin"] as? String, reserva["checkout"] as? String,
                        stringResource(R.string.codigo_idioma)),
                    accion = stringResource(R.string.cambiar).takeIf { editable }
                ) { dialogo = Dialogo.FECHAS }
                val faltaFecha = editable && datoFaltante(reserva) == DatoFaltante.FECHA
                val faltaTitular = datoFaltanteDelTitular(reserva).takeIf { editable }
                val idioma = stringResource(R.string.codigo_idioma)
                paqueteDe(reserva)?.let {
                    FilaDato(stringResource(R.string.paquete), it.nombre(idioma) + " · " + stringResource(R.string.n_de_descuento, it.descuento),
                        accion = null, aviso = if (editable) stringResource(R.string.si_quitas_una_se_pierde) else null) {}
                }
                FilaDato(
                    stringResource(R.string.experiencias),
                    reserva.servicios().map { s ->
                        val n = s.personas()
                        "${tituloDelServicio(s)}: ${pluralStringResource(R.plurals.n_personas, n, n)}" +
                            (cuandoEs(s, idioma)?.let { " · $it" } ?: "")
                    }.joinToString("\n") + (reserva.totalFormateado()?.let { "\n" + stringResource(R.string.total) + ": " + it } ?: ""),
                    accion = stringResource(if (faltaFecha) R.string.completar else R.string.cambiar).takeIf { editable },
                    aviso = if (faltaFecha) textoFaltante(DatoFaltante.FECHA) else null
                ) { dialogo = Dialogo.EXPERIENCIAS }
                FilaDato(
                    stringResource(R.string.pasajeros),
                    if (faltaTitular != null) textoFaltante(faltaTitular)
                    else pasajerosDe(reserva).mapNotNull { (it["nombre"] as? String)?.takeIf(String::isNotBlank) }.joinToString("\n"),
                    accion = stringResource(if (faltaTitular != null) R.string.completar else R.string.cambiar).takeIf { editable },
                    falta = faltaTitular != null
                ) { dialogo = Dialogo.PASAJEROS }
                (reserva["comentario"] as? String)?.takeIf { it.isNotBlank() }?.let {
                    FilaDato(stringResource(R.string.tu_comentario), it, accion = null) {}
                }
            }

            Row(Modifier.fillMaxWidth().background(BESurface)) {
                AccesoDirecto(Icons.AutoMirrored.Outlined.Chat, stringResource(R.string.chat_con_equipo), Modifier.weight(1f)) {
                    navController.navigate("chat/$reservaId")
                }
                AccesoDirecto(Icons.Outlined.Place, stringResource(R.string.ver_en_mapa), Modifier.weight(1f)) {
                    navController.navigate("mapa_filtrado/reserva:$reservaId")
                }
            }

            if (editable) BotonSecundario(
                stringResource(R.string.cancelar_reserva),
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                onClick = { dialogo = Dialogo.CANCELAR },
                color = BEErrorTexto
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (reserva != null) DialogosReserva(dialogo, reserva, reservaId, vm, viajero ?: Viajero()) { dialogo = null }
}

/** Pasajeros cargados; si no hay, el titular con el nombre de la cuenta. */
private fun pasajerosDe(reserva: Map<String, Any>): List<Map<String, Any>> {
    @Suppress("UNCHECKED_CAST")
    val cargados = (reserva["pasajeros"] as? List<*>)?.mapNotNull { it as? Map<String, Any> }.orEmpty()
    return cargados.ifEmpty {
        listOf(mapOf("nombre" to (reserva["fullname"] as? String ?: ""), "dni" to "", "fechaNacimiento" to ""))
    }
}

@Composable
private fun Pasos(estado: String) {
    val actual = when (estado) {
        "pendiente" -> 1
        "confirmada_usuario" -> 2
        "confirmada" -> 3
        else -> 4 // pagada o finalizada: todo hecho
    }
    val nombres = listOf(R.string.paso_reservaste, R.string.paso_confirmas_datos, R.string.paso_confirma_guia, R.string.paso_pagas)
    Row(Modifier.fillMaxWidth().background(BESurface).padding(horizontal = 12.dp, vertical = 16.dp)) {
        nombres.forEachIndexed { i, id ->
            val nombre = stringResource(id)
            val hecho = i < actual
            val descripcion = nombre + ", " + stringResource(
                if (hecho) R.string.paso_listo else if (i == actual) R.string.paso_actual else R.string.paso_falta)
            Column(
                Modifier.weight(1f).clearAndSetSemantics { contentDescription = descripcion },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.size(28.dp).clip(CircleShape)
                        .background(if (hecho) BEPrimaryDark else if (i == actual) BEDark else BEBorder),
                    contentAlignment = Alignment.Center
                ) {
                    if (hecho) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(18.dp))
                    else Text("${i + 1}", style = MaterialTheme.typography.labelMedium,
                        color = if (i == actual) Color.White else BETextSecond)
                }
                Spacer(Modifier.height(6.dp))
                Text(nombre, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center,
                    color = if (hecho) BEExitoTexto else if (i == actual) BETextPrimary else BETextSecond,
                    fontWeight = if (i == actual) FontWeight.Bold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun FilaDato(
    titulo: String, valor: String, accion: String?, falta: Boolean = false, aviso: String? = null, onClick: () -> Unit
) {
    HorizontalDivider(color = BEBorder)
    Surface(onClick = onClick, enabled = accion != null, color = BESurface) {
        Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(titulo, style = MaterialTheme.typography.bodySmall, color = BETextSecond)
                Text(valor, style = MaterialTheme.typography.bodyLarge,
                    color = if (falta) BEAvisoTexto else BETextPrimary,
                    fontWeight = if (falta) FontWeight.Medium else FontWeight.Normal)
                if (aviso != null) Text(aviso, style = MaterialTheme.typography.bodyLarge,
                    color = BEAvisoTexto, fontWeight = FontWeight.Medium)
            }
            if (accion != null) {
                Spacer(Modifier.width(12.dp))
                Text(accion, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, color = BEPrimaryDark)
            }
        }
    }
}

@Composable
private fun AccesoDirecto(icono: ImageVector, texto: String, modifier: Modifier, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp),
        shape = RoundedCornerShape(0.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = BEPrimaryDark)
    ) {
        Icon(icono, null)
        Spacer(Modifier.width(8.dp))
        Text(texto, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun AccionPrincipal(reserva: Map<String, Any>, onDialogo: (Dialogo) -> Unit, onPagar: () -> Unit) {
    val total = reserva.totalFormateado()
    val faltante = datoFaltante(reserva)
    val estado = reserva["estado"] as? String ?: "pendiente"
    val vencida = reservaVencida(reserva)
    if (vencida && estado != "pendiente") return
    val (texto, accion) = when (estado) {
        "pendiente" ->
            if (vencida) stringResource(R.string.cambiar_fechas) to { onDialogo(Dialogo.FECHAS) }
            else if (faltante != null) stringResource(R.string.completar_datos) to {
                onDialogo(if (faltante == DatoFaltante.FECHA) Dialogo.EXPERIENCIAS else Dialogo.PASAJEROS)
            }
            else stringResource(R.string.confirmar_mi_parte) to { onDialogo(Dialogo.CONFIRMAR) }
        "confirmada" -> (if (total != null) stringResource(R.string.pagar_monto, total) else stringResource(R.string.pagar)) to onPagar
        "pagada", "finalizada" -> stringResource(R.string.dejar_resena) to { onDialogo(Dialogo.RESENA) }
        else -> return
    }
    Surface(color = BESurface, shadowElevation = 8.dp) {
        BotonPrincipal(texto, Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp), accion)
    }
}

@Composable
private fun DialogosReserva(
    dialogo: Dialogo?,
    reserva: Map<String, Any>,
    reservaId: String,
    vm: ReservasViewModel,
    viajero: Viajero,
    onCerrar: () -> Unit
) {
    when (dialogo) {
        null -> Unit
        Dialogo.FECHAS -> DateRangePickerDialog(
            initialCheckin = reserva["checkin"] as? String ?: "",
            initialCheckout = reserva["checkout"] as? String ?: "",
            onConfirm = { ci, co -> vm.actualizarFechas(reservaId, ci, co); onCerrar() },
            onDismiss = onCerrar
        )
        Dialogo.EXPERIENCIAS -> ExperienciasDialog(
            checkin = reserva["checkin"] as? String ?: "",
            checkout = reserva["checkout"] as? String ?: "",
            servicios = reserva.servicios().map { s ->
                mapOf(
                    "id"       to (s["id"] as? String ?: ""),
                    "title"    to (s["title"] as? String ?: ""),
                    "price"    to (s["price"] ?: 0.0),
                    "personas" to (s["personas"] ?: 1L),
                    "image"    to (s["image"] as? String ?: ""),
                    "lat"      to (s["lat"] ?: 0.0),
                    "lng"      to (s["lng"] ?: 0.0)
                ) + listOf("fecha", "horario", "title_en").mapNotNull { k ->
                    (s[k] as? String)?.let { k to it }
                }
            },
            onDismiss = onCerrar,
            onConfirm = { actualizados ->
                val total = totalDe(actualizados, paqueteDe(reserva))
                vm.actualizarPasajeros(reservaId, actualizados, total)
                onCerrar()
            }
        )
        Dialogo.PASAJEROS -> PasajerosNombradosDialog(
            // El titular viene completo con los datos del perfil
            pasajeros = pasajerosDe(reserva).let {
                listOf(completarTitular(it.first(), reserva["fullname"] as? String ?: "", viajero)) + it.drop(1)
            },
            onDismiss = onCerrar,
            onConfirm = { vm.actualizarPasajerosNombrados(reservaId, it); onCerrar() }
        )
        Dialogo.CONFIRMAR -> Confirmacion(
            titulo = stringResource(R.string.confirmar_reserva_pregunta),
            texto = stringResource(R.string.una_vez_confirmada_ya_no_vas),
            si = stringResource(R.string.si_confirmar), no = stringResource(R.string.todavia_no),
            color = BEPrimaryDark, onCerrar = onCerrar
        ) { vm.confirmarReserva(reservaId) }
        Dialogo.CANCELAR -> Confirmacion(
            titulo = stringResource(R.string.cancelar_reserva_pregunta),
            texto = stringResource(R.string.esta_accion_no_se_puede_deshacer),
            si = stringResource(R.string.si_cancelar), no = stringResource(R.string.no_volver),
            color = BEErrorTexto, onCerrar = onCerrar
        ) { vm.cancelarReserva(reservaId) }
        Dialogo.RESENA -> ResenaDeReserva(reserva, onCerrar)
    }
}

@Composable
private fun Confirmacion(
    titulo: String, texto: String, si: String, no: String, color: Color,
    onCerrar: () -> Unit, onSi: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onCerrar,
        containerColor = BESurface,
        title = { Text(titulo, fontWeight = FontWeight.Bold, color = BETextPrimary) },
        text = { Text(texto, style = MaterialTheme.typography.bodyMedium, color = BETextSecond) },
        confirmButton = {
            Button(
                onClick = { onSi(); onCerrar() },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = color)
            ) { Text(si, color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text(no, color = BETextSecond) } }
    )
}
