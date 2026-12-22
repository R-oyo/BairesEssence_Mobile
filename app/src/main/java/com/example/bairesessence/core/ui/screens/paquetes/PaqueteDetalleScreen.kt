package com.example.bairesessence.core.ui.screens.paquetes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.example.bairesessence.R
import com.example.bairesessence.core.ui.components.DateRangePickerDialog
import com.example.bairesessence.core.ui.components.DiaYHorario
import com.example.bairesessence.core.ui.screens.carrito.CarritoViewModel
import com.example.bairesessence.core.ui.screens.home.CarritoPanel
import com.example.bairesessence.core.ui.screens.reservas.BotonPrincipal
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.firebase.FirestoreRepository
import com.example.bairesessence.data.model.Paquete
import com.example.bairesessence.data.model.Servicio
import com.example.bairesessence.data.model.Turno
import com.example.bairesessence.data.model.armarAgenda
import com.example.bairesessence.data.model.diasNecesarios
import com.example.bairesessence.data.model.paraCarrito
import com.example.bairesessence.data.model.rangoLegible

/** Un paquete: con las fechas del viaje propone día y horario para cada actividad, y se puede cambiar cualquiera. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaqueteDetalleScreen(navController: NavController, paqueteId: String, carritoVm: CarritoViewModel) {
    val idioma = stringResource(R.string.codigo_idioma)
    val carrito by carritoVm.state.collectAsState()
    var datos by remember { mutableStateOf<Pair<Paquete, List<Servicio>>?>(null) }
    var cargando by remember { mutableStateOf(true) }
    var personas by remember { mutableIntStateOf(1) }
    var eligeFechas by remember { mutableStateOf(false) }
    var mostrarCarrito by remember { mutableStateOf(false) }

    LaunchedEffect(paqueteId) {
        datos = runCatching { FirestoreRepository.fetchPaquetes() }.getOrNull()?.firstOrNull { it.first.id == paqueteId }
        cargando = false
    }

    val actividades = datos?.second.orEmpty()
    val conFechas = carrito.checkin.isNotBlank()
    val sugerida = remember(actividades, carrito.checkin, carrito.checkout) {
        if (conFechas) armarAgenda(actividades, carrito.checkin, carrito.checkout) else emptyMap()
    }
    // Lo que cambia el turista; con otras fechas se vuelve a proponer
    val cambios = remember(carrito.checkin, carrito.checkout) { mutableStateMapOf<String, Turno>() }
    fun turno(s: Servicio) = cambios[s.id] ?: sugerida[s.id] ?: Turno()
    fun enCarrito(s: Servicio) = turno(s).let { s.paraCarrito(personas).copy(fecha = it.fecha, horario = it.horario) }
    val faltan = if (conFechas) actividades.count { !enCarrito(it).listo(carrito.checkin, carrito.checkout) } else 0

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(datos?.first?.nombre(idioma) ?: stringResource(R.string.paquete), fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.volver), tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BEDark)
            )
        },
        bottomBar = {
            datos?.let { (paquete, _) ->
                Surface(color = BESurface, shadowElevation = 8.dp) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp)) {
                        PrecioPaquete(paquete, actividades, personas)
                        Spacer(Modifier.height(8.dp))
                        if (faltan > 0) Text(pluralStringResource(R.plurals.falta_dia_de_n, faltan, faltan), Modifier.padding(bottom = 8.dp),
                            style = MaterialTheme.typography.bodyMedium, color = BEErrorTexto)
                        BotonPrincipal(stringResource(if (conFechas) R.string.reservar_paquete else R.string.elegir_fechas_del_viaje), Modifier.fillMaxWidth()) {
                            if (!conFechas) eligeFechas = true
                            else if (faltan == 0) {
                                carritoVm.agregarPaquete(paquete, actividades.map(::enCarrito))
                                mostrarCarrito = true
                            }
                        }
                    }
                }
            }
        },
        containerColor = BEBackground
    ) { innerPadding ->
        val (paquete, _) = datos ?: run {
            Box(Modifier.fillMaxSize().padding(innerPadding), contentAlignment = Alignment.Center) {
                if (cargando) CircularProgressIndicator(color = BEPrimary)
                else Text(stringResource(R.string.paquete_no_encontrado), color = BETextSecond)
            }
            return@Scaffold
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(Modifier.fillMaxWidth().background(BESurface)) {
                    Box {
                        AsyncImage(paquete.imagen.ifBlank { actividades.first().image }, contentDescription = null,
                            contentScale = ContentScale.Crop, modifier = Modifier.fillMaxWidth().height(180.dp).background(BEBorder))
                        Etiqueta(paquete.descuento, Modifier.padding(12.dp))
                    }
                    Column(Modifier.padding(16.dp)) {
                        Text(paquete.nombre(idioma), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BETextPrimary)
                        Text(stringResource(R.string.paquete_de, paquete.agencia.ifBlank { "Baires Essence" }),
                            style = MaterialTheme.typography.bodyMedium, color = BETextSecond)
                        Spacer(Modifier.height(8.dp))
                        Text(paquete.descripcion(idioma), style = MaterialTheme.typography.bodyLarge, color = BETextPrimary)
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = { eligeFechas = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = BEPrimaryDark)) {
                            Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (conFechas) rangoLegible(carrito.checkin, carrito.checkout, idioma) else stringResource(R.string.elegir_fechas_del_viaje),
                                fontWeight = FontWeight.SemiBold)
                        }
                        val dias = remember(actividades) { diasNecesarios(actividades) }
                        Text(pluralStringResource(R.plurals.hacen_falta_n_dias, dias, dias), style = MaterialTheme.typography.bodyMedium, color = BETextSecond)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.cuantos_son), Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = BETextPrimary)
                            IconButton(onClick = { personas = (personas - 1).coerceAtLeast(1) }) { Text("−", color = BEPrimaryDark, fontWeight = FontWeight.Bold) }
                            Text("$personas", fontWeight = FontWeight.Bold, color = BETextPrimary)
                            IconButton(onClick = { personas++ }) { Text("+", color = BEPrimaryDark, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text(pluralStringResource(R.plurals.n_actividades, actividades.size, actividades.size),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BETextPrimary)
                    Text(stringResource(if (conFechas) R.string.agenda_que_proponemos else R.string.elegi_fechas_y_proponemos),
                        style = MaterialTheme.typography.bodyMedium, color = BETextSecond)
                }
            }
            items(actividades, key = { it.id }) { s ->
                Card(onClick = { navController.navigate("detalle/${s.id}") }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(14.dp), colors = CardDefaults.cardColors(containerColor = BESurface)) {
                    Column(Modifier.padding(12.dp)) {
                        Row {
                            AsyncImage(s.image, contentDescription = null, contentScale = ContentScale.Crop,
                                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(10.dp)).background(BEBorder))
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(s.titulo(idioma), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BETextPrimary)
                                Text(listOf(s.duracionEn(idioma), s.ubicacion).filter { it.isNotBlank() }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall, color = BETextSecond)
                                if (s.idioma.isNotBlank()) Text(s.idiomasEn(idioma), style = MaterialTheme.typography.bodySmall, color = BETextSecond)
                            }
                        }
                        if (conFechas) {
                            Spacer(Modifier.height(8.dp))
                            DiaYHorario(s.id, s.oferta, carrito.checkin, carrito.checkout, turno(s).fecha, turno(s).horario, personas,
                                onFecha = { cambios[s.id] = turno(s).copy(fecha = it) },
                                onHorario = { cambios[s.id] = turno(s).copy(horario = it) })
                        }
                    }
                }
            }
        }
    }

    if (eligeFechas) DateRangePickerDialog(
        initialCheckin = carrito.checkin, initialCheckout = carrito.checkout,
        onConfirm = { ci, co -> carritoVm.setFechas(ci, co); eligeFechas = false },
        onDismiss = { eligeFechas = false }
    )
    if (mostrarCarrito) CarritoPanel(carritoVm = carritoVm, navController = navController, onClose = { mostrarCarrito = false })
}
