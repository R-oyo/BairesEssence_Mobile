package com.example.bairesessence.core.ui.screens.reservas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Luggage
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.example.bairesessence.R
import com.example.bairesessence.core.ui.components.BottomBar
import com.example.bairesessence.core.ui.components.ResenaDialog
import com.example.bairesessence.core.ui.components.etiquetaEstado
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.model.DatoFaltante
import com.example.bairesessence.data.model.datoFaltante
import com.example.bairesessence.data.model.rangoLegible
import com.example.bairesessence.data.model.reservaVencida
import com.google.firebase.auth.FirebaseAuth

/** Los "servicios" de una reserva como los guarda Firestore. */
internal fun Map<String, Any>.servicios(): List<Map<*, *>> =
    (this["servicios"] as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()

internal fun Map<*, *>.personas(): Int = (this["personas"] as? Number)?.toInt() ?: 1

internal fun pesos(monto: Double): String = "$" + "%,.0f".format(monto).replace(",", ".")

internal fun Map<String, Any>.totalFormateado(): String? =
    (this["total"] as? Number)?.toDouble()?.takeIf { it > 0 }?.let(::pesos)

/** Qué falta para confirmar, en palabras del usuario. */
@Composable
internal fun textoFaltante(faltante: DatoFaltante): String = stringResource(
    when (faltante) {
        DatoFaltante.FECHA -> R.string.falta_fecha_actividad
        DatoFaltante.NOMBRE -> R.string.falta_nombre_titular
        DatoFaltante.DNI -> R.string.falta_dni_titular
    }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MisReservasScreen(navController: NavController) {
    val user = FirebaseAuth.getInstance().currentUser
    val vm: ReservasViewModel = viewModel()
    val reservas by vm.reservas.collectAsState()
    val cargando by vm.cargando.collectAsState()
    val fetchError by vm.fetchError.collectAsState()
    var resenaTarget by remember { mutableStateOf<Map<String, Any>?>(null) }

    LaunchedEffect(user?.uid) {
        if (user?.uid != null) vm.cargar(user.uid)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(R.string.mis_reservas), fontWeight = FontWeight.SemiBold, color = Color.White)
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BEDark)
            )
        },
        bottomBar = { BottomBar(navController) },
        containerColor = BEBackground
    ) { innerPadding ->
        when {
            cargando -> Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BEPrimary)
            }

            fetchError -> Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = BEError, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.error_al_cargar_reservas), color = BEError, style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(onClick = { user?.uid?.let(vm::cargar) }) {
                        Text(stringResource(R.string.reintentar), color = BEPrimaryDark)
                    }
                }
            }

            reservas.isEmpty() -> Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.Luggage, contentDescription = null, tint = BETextMuted, modifier = Modifier.size(64.dp))
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(R.string.no_tenes_reservas_todavia), style = MaterialTheme.typography.titleMedium, color = BETextSecond)
                    Spacer(Modifier.height(12.dp))
                    BotonPrincipal(stringResource(R.string.explorar_experiencias)) { navController.navigate("home") }
                }
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(reservas, key = { it["id"] as? String ?: it.hashCode() }) { r ->
                    val id = r["id"] as? String ?: ""
                    TarjetaReserva(
                        reserva = r,
                        onDetalle = { navController.navigate("reserva/$id") },
                        onPagar = { navController.navigate("pago_detalle/$id") },
                        onResena = { resenaTarget = r },
                        onChat = { navController.navigate("chat/$id") },
                        onMapa = { navController.navigate("mapa_filtrado/reserva:$id") }
                    )
                }
            }
        }
    }

    resenaTarget?.let { ResenaDeReserva(it) { resenaTarget = null } }
}

/** Una reserva con lo que falta hacer y una sola acción principal, según el estado. */
@Composable
private fun TarjetaReserva(
    reserva: Map<String, Any>,
    onDetalle: () -> Unit,
    onPagar: () -> Unit,
    onResena: () -> Unit,
    onChat: () -> Unit,
    onMapa: () -> Unit
) {
    val estado = reserva["estado"] as? String ?: "pendiente"
    val servicios = reserva.servicios()
    val personas = servicios.maxOfOrNull { it.personas() } ?: 1
    val total = reserva.totalFormateado()

    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onDetalle),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BESurface),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row {
                AsyncImage(
                    model = servicios.firstOrNull()?.get("image"),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp))
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(tituloDe(servicios), style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold, color = BETextPrimary,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        rangoLegible(reserva["checkin"] as? String, reserva["checkout"] as? String,
                            stringResource(R.string.codigo_idioma)) +
                            " · " + pluralStringResource(R.plurals.n_personas, personas, personas),
                        style = MaterialTheme.typography.bodyMedium, color = BETextSecond
                    )
                    if (total != null) Text(total, style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold, color = BETextPrimary)
                }
            }

            Spacer(Modifier.height(12.dp))
            AvisoEstado(reserva)
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val ancho = Modifier.weight(1f)
                when {
                    reservaVencida(reserva) -> if (estado == "pendiente")
                        BotonPrincipal(stringResource(R.string.cambiar_fechas), ancho, onDetalle)
                    else BotonSecundario(stringResource(R.string.ver_detalle), ancho, onDetalle)
                    estado == "pendiente" -> BotonPrincipal(
                        stringResource(if (datoFaltante(reserva) != null) R.string.completar_datos else R.string.revisar_y_confirmar),
                        ancho, onDetalle)
                    estado == "confirmada" -> BotonPrincipal(
                        if (total != null) stringResource(R.string.pagar_monto, total) else stringResource(R.string.pagar),
                        ancho, onPagar)
                    estado == "pagada" || estado == "finalizada" -> BotonSecundario(stringResource(R.string.dejar_resena), ancho, onResena)
                    else -> BotonSecundario(stringResource(R.string.ver_detalle), ancho, onDetalle)
                }
                BotonIcono(Icons.AutoMirrored.Outlined.Chat, stringResource(R.string.chat_con_equipo), onChat)
                BotonIcono(Icons.Outlined.Place, stringResource(R.string.ver_en_mapa), onMapa)
            }
        }
    }
}

/** Título de un servicio de la reserva en el idioma de la app ("title_en" lo suma FirestoreRepository). */
@Composable
internal fun tituloDelServicio(servicio: Map<*, *>?): String {
    val ingles = (servicio?.get("title_en") as? String).takeIf { stringResource(R.string.codigo_idioma) == "en" }
    return ingles?.takeIf { it.isNotBlank() } ?: (servicio?.get("title") as? String)?.takeIf { it.isNotBlank() }
        ?: stringResource(R.string.experiencia)
}

@Composable
internal fun tituloDe(servicios: List<Map<*, *>>): String {
    val primero = tituloDelServicio(servicios.firstOrNull())
    return if (servicios.size > 1) stringResource(R.string.titulo_y_mas, primero, servicios.size - 1) else primero
}

/** Estado de la reserva dicho como lo que sigue. */
@Composable
internal fun AvisoEstado(reserva: Map<String, Any>, modifier: Modifier = Modifier) {
    val estado = reserva["estado"] as? String ?: "pendiente"
    val motivo = (reserva["motivoCancelacion"] as? String)?.takeIf { it.isNotBlank() }
    val faltante = datoFaltante(reserva)
    val vencida = reservaVencida(reserva)
    val (texto, fondo, color) = when {
        vencida && estado == "pendiente" -> Triple(stringResource(R.string.aviso_vencida_pendiente), BEAvisoFondo, BEAvisoTexto)
        vencida -> Triple(stringResource(R.string.aviso_vencida), BESurfaceVar, BETextSecond)
        estado == "pendiente" -> Triple(
            if (faltante != null) textoFaltante(faltante) else stringResource(R.string.datos_completos_falta_confirmar),
            BEAvisoFondo, BEAvisoTexto)
        estado == "confirmada_usuario" -> Triple(stringResource(R.string.aviso_esperando_guia), BESurfaceVar, BETextSecond)
        estado == "confirmada" -> Triple(stringResource(R.string.aviso_ya_podes_pagar), BEExitoFondo, BEExitoTexto)
        estado == "cancelada" -> Triple(
            stringResource(R.string.cancelada) + (motivo?.let { ": $it" } ?: ""), BEError.copy(0.08f), BEErrorTexto)
        else -> Triple(stringResource(etiquetaEstado(estado)), BEExitoFondo, BEExitoTexto)
    }
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp), color = fondo) {
        Text(texto, Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            style = MaterialTheme.typography.bodyMedium, color = color)
    }
}

@Composable
internal fun BotonPrincipal(texto: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BEPrimaryDark, contentColor = Color.White)
    ) { Text(texto, fontWeight = FontWeight.SemiBold) }
}

@Composable
internal fun BotonSecundario(texto: String, modifier: Modifier = Modifier, onClick: () -> Unit, color: Color = BEPrimaryDark) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = BESurface, contentColor = color),
        border = BorderStroke(1.dp, color.copy(0.5f))
    ) { Text(texto, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun BotonIcono(icono: ImageVector, descripcion: String, onClick: () -> Unit) {
    OutlinedIconButton(
        onClick = onClick,
        modifier = Modifier.size(48.dp),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BEBorder),
        colors = IconButtonDefaults.outlinedIconButtonColors(contentColor = BEPrimaryDark)
    ) { Icon(icono, contentDescription = descripcion) }
}

/** Reseña de la primera experiencia de la reserva. */
@Composable
internal fun ResenaDeReserva(reserva: Map<String, Any>, onCerrar: () -> Unit) {
    val servicio = reserva.servicios().firstOrNull()
    ResenaDialog(
        reservaId = reserva["id"] as? String ?: "",
        servicioId = servicio?.get("id") as? String ?: "",
        servicioTitle = servicio?.get("title") as? String ?: stringResource(R.string.la_experiencia),
        onDismiss = onCerrar,
        onSuccess = onCerrar
    )
}
