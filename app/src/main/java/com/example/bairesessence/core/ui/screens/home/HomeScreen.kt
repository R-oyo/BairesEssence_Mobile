package com.example.bairesessence.core.ui.screens.home

import androidx.compose.ui.res.stringResource
import com.example.bairesessence.R
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import kotlinx.coroutines.tasks.await
import com.example.bairesessence.core.ui.components.Marca
import com.example.bairesessence.core.navigation.Screen
import com.example.bairesessence.core.ui.components.BottomBar
import com.example.bairesessence.core.ui.components.DateRangePickerDialog
import com.example.bairesessence.core.ui.components.ServicioCard
import com.example.bairesessence.core.ui.screens.carrito.CarritoViewModel
import com.example.bairesessence.core.ui.screens.paquetes.TarjetaPaquete
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.firebase.FirestoreRepository
import com.example.bairesessence.data.model.Servicio
import com.example.bairesessence.data.model.rangoLegible
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

// (clave Firestore, título visible en el carrusel)
private val CATEGORIAS = listOf(
    "Tours"         to R.string.cat_tours,
    "Gastronomia"   to R.string.cat_gastronomia,
    "Traslados"     to R.string.cat_traslados,
    "Experiencias"  to R.string.cat_experiencias
)

// Cerrado una vez, no vuelve hasta abrir la app de nuevo
private var avisoEmailCerrado by mutableStateOf(false)

@Composable
fun CatalogoScreen(
    navController: NavController,
    carritoVm: CarritoViewModel,
    homeVm: HomeViewModel
) {
    val carritoState by carritoVm.state.collectAsState()
    val servicios by homeVm.servicios.collectAsState()
    val cargando by homeVm.cargando.collectAsState()
    val fetchError by homeVm.fetchError.collectAsState()
    val favoritoIds by homeVm.favoritoIds.collectAsState()
    val paquetes by homeVm.paquetes.collectAsState()
    var busqueda by remember { mutableStateOf("") }
    var mostrarCarrito by remember { mutableStateOf(false) }

    var mostrarFechasDialog by remember { mutableStateOf(false) }

    val focusManager = LocalFocusManager.current
    val user = FirebaseAuth.getInstance().currentUser
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var emailVerificado by remember { mutableStateOf(user?.isEmailVerified == true) }

    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scope.launch {
                    runCatching { FirebaseAuth.getInstance().currentUser?.reload()?.await() }
                    emailVerificado = FirebaseAuth.getInstance().currentUser?.isEmailVerified == true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(user?.uid) {
        homeVm.cargar(user?.uid)
    }

    // Filtra por fechas (se aplica siempre, tanto al carrusel como a búsqueda)
    val porFecha = servicios.filter { s ->
        val ci = carritoState.checkin; val co = carritoState.checkout
        ci.isBlank() || co.isBlank() || s.disponibleEn(ci, co)
    }
    // Resultados de búsqueda textual
    val resultados = if (busqueda.isNotBlank())
        porFecha.filter { s ->
            listOf(s.title, s.description, s.title_en, s.description_en).any { it.contains(busqueda, true) }
        }
    else emptyList()
    // Secciones del carrusel agrupadas por categoría
    val seccionesCarrusel = CATEGORIAS.mapNotNull { (key, titulo) ->
        val svcs = porFecha.filter { it.categoria.equals(key, true) }
        if (svcs.isNotEmpty()) Pair(titulo, svcs) else null
    }

    Scaffold(
        containerColor = BEBackground,
        bottomBar = { BottomBar(navController) }
    ) { innerPadding ->
        // Verde oscuro detrás de la barra de estado: la hora y la batería van en blanco
        Box(modifier = Modifier.fillMaxSize().background(BEDark).padding(innerPadding).background(BEBackground)) {
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {

                // ── Banner verificación de email
                val authUser = FirebaseAuth.getInstance().currentUser
                val isGoogleUser = authUser?.providerData?.any { it.providerId == "google.com" } == true
                if (authUser != null && !emailVerificado && !isGoogleUser) {
                    item {
                        var sent by remember { mutableStateOf(false) }
                        if (!avisoEmailCerrado) {
                            Surface(
                                modifier = androidx.compose.ui.Modifier.fillMaxWidth().background(BEDark).padding(horizontal = 16.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = BEAvisoFondo
                            ) {
                                Row(
                                    modifier = androidx.compose.ui.Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(modifier = androidx.compose.ui.Modifier.weight(1f)) {
                                        Text(stringResource(R.string.verifica_tu_email), fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BEAvisoTexto)
                                        Text(if (sent) stringResource(R.string.mail_enviado_revisa_tu_bandeja) else stringResource(R.string.tu_cuenta_no_esta_verificada),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = BEAvisoTexto)
                                    }
                                    if (!sent) {
                                        TextButton(onClick = { authUser.sendEmailVerification(); sent = true }) {
                                            Text(stringResource(R.string.reenviar), style = MaterialTheme.typography.bodySmall,
                                                color = BEAvisoTexto, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    TextButton(onClick = { avisoEmailCerrado = true }) {
                                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cerrar),
                                            tint = BEAvisoTexto,
                                            modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // ── Dark header
                item {
                    Column(modifier = Modifier.background(BEDark).padding(horizontal = 20.dp, vertical = 16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Marca(simbolo = 30.dp, estilo = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(onClick = { navController.navigate(Screen.Mapa.route) }) {
                                    Icon(Icons.Default.Map, stringResource(R.string.mapa), tint = Color.White)
                                }
                                BadgedBox(badge = {
                                    if (carritoState.items.isNotEmpty())
                                        Badge(containerColor = BESol, contentColor = BEDark) { Text("${carritoState.items.size}") }
                                }) {
                                    IconButton(onClick = { mostrarCarrito = true }) {
                                        Icon(Icons.Default.ShoppingCart, stringResource(R.string.carrito), tint = Color.White)
                                    }
                                }
                                IconButton(onClick = { navController.navigate(Screen.Perfil.route) }) {
                                    Icon(Icons.Default.Person, stringResource(R.string.perfil), tint = Color.White)
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        // Search bar
                        OutlinedTextField(
                            value = busqueda, onValueChange = { busqueda = it },
                            placeholder = { Text(stringResource(R.string.buscar_experiencias), color = Color.White.copy(0.45f)) },
                            leadingIcon = { Icon(Icons.Default.Search, null, tint = Color.White.copy(0.6f)) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BEPrimaryLight,
                                unfocusedBorderColor = Color.White.copy(0.25f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = Color.White
                            )
                        )

                        Spacer(Modifier.height(8.dp))

                        // Date chip — optional, opens inline dialog
                        TextButton(
                            onClick = { mostrarFechasDialog = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = BEPrimaryLight)
                        ) {
                            if (carritoState.checkin.isNotBlank()) {
                                Text(rangoLegible(carritoState.checkin, carritoState.checkout, stringResource(R.string.codigo_idioma)),
                                    style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.width(6.dp))
                                Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.editar_fechas),
                                    modifier = Modifier.size(14.dp))
                            } else {
                                Text(stringResource(R.string.agregar_fechas_de_viaje),
                                    style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // ── Skeleton mientras carga
                if (cargando) {
                    items(3) {
                        Card(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = BESurface)
                        ) {
                            Column {
                                Box(Modifier.fillMaxWidth().height(180.dp).background(BESurfaceVar))
                                Column(Modifier.padding(12.dp)) {
                                    Box(Modifier.fillMaxWidth(0.7f).height(14.dp).background(BESurfaceVar, RoundedCornerShape(4.dp)))
                                    Spacer(Modifier.height(8.dp))
                                    Box(Modifier.fillMaxWidth(0.45f).height(12.dp).background(BESurfaceVar, RoundedCornerShape(4.dp)))
                                }
                            }
                        }
                    }
                } else if (fetchError) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.Warning, contentDescription = null, tint = BEError, modifier = Modifier.size(48.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(stringResource(R.string.error_al_cargar_experiencias), color = BEError,
                                    style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                } else if (busqueda.isNotBlank()) {
                    // ── Resultados de búsqueda (lista vertical)
                    item {
                        Text(
                            "${resultados.size} resultado${if (resultados.size != 1) "s" else ""} para \"$busqueda\"",
                            style = MaterialTheme.typography.bodySmall, color = BETextMuted,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        )
                    }
                    if (resultados.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.Search, contentDescription = null, tint = BETextMuted, modifier = Modifier.size(48.dp))
                                    Spacer(Modifier.height(8.dp))
                                    Text(stringResource(R.string.sin_resultados), style = MaterialTheme.typography.titleSmall, color = BETextSecond)
                                    TextButton(onClick = { busqueda = "" }) {
                                        Text(stringResource(R.string.limpiar_busqueda), color = BEPrimary)
                                    }
                                }
                            }
                        }
                    } else {
                        items(resultados) { s ->
                            Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
                                ServicioCard(
                                    servicio = s,
                                    enCarrito = carritoVm.estaEnCarrito(s.id),
                                    esFavorito = s.id in favoritoIds,
                                    onFavoritoClick = { if (user != null) homeVm.toggleFavorito(user.uid, s.id) },
                                    onClick = { navController.navigate("detalle/${s.id}") }
                                )
                            }
                        }
                    }
                } else {
                    // ── Carrusel por categoría (modo descubrimiento)
                    if (seccionesCarrusel.isEmpty()) {
                        item {
                            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Default.DateRange, contentDescription = null, tint = BETextMuted, modifier = Modifier.size(48.dp))
                                    Spacer(Modifier.height(8.dp))
                                    Text(stringResource(R.string.no_hay_experiencias_en_esas_fechas),
                                        style = MaterialTheme.typography.titleSmall, color = BETextSecond)
                                    TextButton(onClick = { carritoVm.setFechas("", "") }) {
                                        Text(stringResource(R.string.quitar_filtro_de_fechas), color = BEPrimary)
                                    }
                                }
                            }
                        }
                    } else {
                        if (paquetes.isNotEmpty()) item {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.paquetes_especiales),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BETextPrimary
                                )
                                TextButton(onClick = { navController.navigate(Screen.Paquetes.route) }) {
                                    Text(stringResource(R.string.ver_todos), color = BEPrimary, style = MaterialTheme.typography.bodySmall)
                                    Spacer(Modifier.width(4.dp))
                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null,
                                        tint = BEPrimary, modifier = Modifier.size(14.dp))
                                }
                            }
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(paquetes, key = { it.first.id }) { (paquete, actividades) ->
                                    TarjetaPaquete(paquete, actividades, Modifier.width(260.dp), compacta = true) {
                                        navController.navigate("paquete_detalle/${paquete.id}")
                                    }
                                }
                            }
                        }
                        items(seccionesCarrusel) { (titulo, svcs) ->
                            Column(modifier = Modifier.padding(vertical = 12.dp)) {
                                Text(
                                    stringResource(titulo),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BETextPrimary,
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(svcs) { s ->
                                        ServicioCard(
                                            servicio = s,
                                            enCarrito = carritoVm.estaEnCarrito(s.id),
                                            esFavorito = s.id in favoritoIds,
                                            onFavoritoClick = { if (user != null) homeVm.toggleFavorito(user.uid, s.id) },
                                            onClick = { navController.navigate("detalle/${s.id}") },
                                            modifier = Modifier.width(220.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (mostrarCarrito) {
        CarritoPanel(carritoVm = carritoVm, navController = navController, onClose = { mostrarCarrito = false })
    }

    // ── Date picker dialog
    if (mostrarFechasDialog) {
        DateRangePickerDialog(
            initialCheckin = carritoState.checkin,
            initialCheckout = carritoState.checkout,
            onConfirm = { ci, co ->
                carritoVm.setFechas(ci, co)
                mostrarFechasDialog = false
            },
            onDismiss = { mostrarFechasDialog = false },
            onClearDates = if (carritoState.checkin.isNotBlank()) {
                { carritoVm.setFechas("", ""); mostrarFechasDialog = false }
            } else null
        )
    }
}

// ── MainScreen
@Composable
fun MainScreen(navController: NavController, carritoVm: CarritoViewModel = viewModel()) {
    val homeVm: HomeViewModel = viewModel()
    // "Atrás" en Inicio deja la app de fondo: si se cerrara, se perdería el carrito
    val activity = LocalContext.current as? Activity
    BackHandler { activity?.moveTaskToBack(true) }
    CatalogoScreen(navController = navController, carritoVm = carritoVm, homeVm = homeVm)
}
