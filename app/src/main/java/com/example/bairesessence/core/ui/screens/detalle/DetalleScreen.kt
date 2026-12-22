package com.example.bairesessence.core.ui.screens.detalle

import androidx.compose.ui.res.stringResource
import com.example.bairesessence.R
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import com.example.bairesessence.core.ui.screens.carrito.CarritoViewModel
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.firebase.FirestoreRepository
import com.example.bairesessence.data.model.paraCarrito
import com.example.bairesessence.data.model.fechaConAnio
import com.example.bairesessence.data.model.hoyIso
import com.example.bairesessence.data.model.Servicio

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalleScreen(
    navController: NavController,
    servicioId: String,
    carritoVm: CarritoViewModel = viewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val user = FirebaseAuth.getInstance().currentUser
    var servicio by remember { mutableStateOf<Servicio?>(null) }
    var cargando by remember { mutableStateOf(true) }
    var personas by remember { mutableStateOf(1) }
    var esFavorito by remember { mutableStateOf(false) }
    var reviews by remember { mutableStateOf(listOf<Map<String, Any>>()) }
    val carritoState by carritoVm.state.collectAsState()
    val enCarrito = carritoVm.estaEnCarrito(servicioId)

    LaunchedEffect(servicioId) {
        servicio = try { FirestoreRepository.fetchServicioById(servicioId) } catch (e: Exception) { null }
        if (user != null) {
            esFavorito = try {
                servicioId in FirestoreRepository.fetchFavoritoIds(user.uid)
            } catch (e: Exception) { false }
        }
        reviews = try { FirestoreRepository.fetchReviewsByServicio(servicioId) } catch (_: Exception) { emptyList() }
        cargando = false
    }

    if (cargando) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = BEPrimary)
        }
        return
    }

    val s = servicio ?: run {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.no_se_encontro_la_experiencia), color = BETextSecond)
        }
        return
    }

    val idiomaApp = stringResource(R.string.codigo_idioma)
    val titulo = s.titulo(idiomaApp)
    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
            // Hero: galería deslizable
            val galeria = s.galeria
            val pagerState = rememberPagerState { galeria.size.coerceAtLeast(1) }
            var verCredito by remember { mutableStateOf(false) }
            Box(modifier = Modifier.fillMaxWidth().height(300.dp)) {
                if (galeria.isEmpty()) {
                    Box(
                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Image,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    HorizontalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                        AsyncImage(
                            model = galeria[page],
                            contentDescription = if (galeria.size > 1)
                                stringResource(R.string.foto_n_de, titulo, page + 1, galeria.size) else titulo,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
                Box(Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color.Black.copy(0.3f), Color.Transparent, Color.Black.copy(0.5f)))
                ))
                // Botón de información con el crédito de la foto visible (lo exigen las licencias Creative Commons)
                galeria.getOrNull(pagerState.currentPage)?.let { s.creditoDe(it) }?.let { credito ->
                    // El globo va arriba del botón para no tapar los puntos indicadores
                    Column(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(end = 4.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        if (verCredito) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(0.75f),
                                modifier = Modifier.padding(end = 8.dp).widthIn(max = 260.dp)
                            ) {
                                Text(
                                    text = credito,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        .semantics { liveRegion = LiveRegionMode.Polite }
                                )
                            }
                        }
                        IconButton(onClick = { verCredito = !verCredito }) {
                            Surface(shape = CircleShape, color = Color.White.copy(0.9f)) {
                                Icon(
                                    Icons.Outlined.Info,
                                    contentDescription = if (verCredito) stringResource(R.string.ocultar_credito_de_la_foto)
                                        else stringResource(R.string.ver_credito_de_la_foto),
                                    modifier = Modifier.padding(6.dp).size(20.dp),
                                    tint = BETextPrimary
                                )
                            }
                        }
                    }
                }
                if (galeria.size > 1) {
                    Row(
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        repeat(galeria.size) { i ->
                            Box(
                                Modifier.size(if (i == pagerState.currentPage) 8.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(if (i == pagerState.currentPage) 1f else 0.5f))
                            )
                        }
                    }
                }
                // Back button
                IconButton(onClick = { navController.popBackStack() }, modifier = Modifier.statusBarsPadding().padding(8.dp)) {
                    Surface(shape = RoundedCornerShape(99.dp), color = Color.White.copy(0.9f)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.padding(8.dp), tint = BETextPrimary)
                    }
                }
                // Favorite button — top right of hero
                if (user != null) {
                    Surface(
                        modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(8.dp),
                        shape = RoundedCornerShape(99.dp),
                        color = Color.White.copy(0.9f)
                    ) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    runCatching { FirestoreRepository.toggleFavorito(user.uid, servicioId) }
                                        .onSuccess { esFavorito = it }
                                }
                            },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = if (esFavorito) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                contentDescription = stringResource(R.string.favorito),
                                tint = if (esFavorito) BEError else BETextMuted
                            )
                        }
                    }
                }
                if (s.categoria.isNotBlank()) {
                    Surface(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
                        shape = RoundedCornerShape(99.dp), color = BEPrimary) {
                        Text(s.categoriaEn(stringResource(R.string.codigo_idioma)).uppercase(), modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Column(modifier = Modifier.background(BEBackground).padding(20.dp)) {
                Text(titulo, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))

                // Info rápida
                val oferta = s.oferta
                val idioma = stringResource(R.string.codigo_idioma)
                // Si ya empezó alcanza con decir hasta cuándo
                val desde = oferta.desde?.takeIf { it > hoyIso() }?.let { fechaConAnio(it, idioma) }
                val hasta = oferta.hasta?.let { fechaConAnio(it, idioma) }
                val vigencia = when {
                    desde != null && hasta != null -> "$desde – $hasta"
                    hasta != null -> stringResource(R.string.hasta_fecha, hasta)
                    desde != null -> stringResource(R.string.desde_fecha, desde)
                    else -> null
                }
                if (s.duracion.isNotBlank() || s.idioma.isNotBlank() || s.ubicacion.isNotBlank() || vigencia != null) {
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = BESurface)) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (s.duracion.isNotBlank()) InfoRow(Icons.Default.Schedule, stringResource(R.string.duracion), s.duracionEn(idioma))
                            if (s.idioma.isNotBlank()) InfoRow(Icons.Default.Language, stringResource(R.string.idioma), s.idiomasEn(idioma))
                            if (s.ubicacion.isNotBlank()) InfoRow(Icons.Default.LocationOn, stringResource(R.string.ubicacion), s.ubicacion)
                            if (vigencia != null) InfoRow(Icons.Default.DateRange, stringResource(R.string.disponible), vigencia)
                            if (oferta.horarios.isNotEmpty()) InfoRow(Icons.Default.Schedule, stringResource(R.string.horarios),
                                listOf(oferta.horarios.first(), oferta.horarios.last()).distinct().joinToString(" – "))
                            if (oferta.cupoMaximo != null) InfoRow(Icons.Default.Group, stringResource(R.string.cupos),
                                stringResource(R.string.lugares_por_dia, oferta.cupoMaximo))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }

                if (s.tieneMapa) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            val uri = Uri.parse("geo:${s.lat},${s.lng}?q=${s.lat},${s.lng}(${Uri.encode(s.title)})")
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BEPrimary),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BEPrimary.copy(0.4f))
                    ) { Text(stringResource(R.string.ver_ubicacion_en_maps), fontWeight = FontWeight.SemiBold) }
                }

                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.descripcion), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                Text(s.descripcion(idiomaApp), style = MaterialTheme.typography.bodyMedium, color = BETextSecond)

                if (s.incluye.isNotBlank()) {
                    Spacer(Modifier.height(16.dp))
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = BEExitoFondo)) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(R.string.que_incluye), style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold, color = BEPrimaryDark)
                            Spacer(Modifier.height(4.dp))
                            Text(s.queIncluye(idiomaApp), style = MaterialTheme.typography.bodyMedium, color = BEPrimary)
                        }
                    }
                }

                if (s.whatsapp.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            val uri = Uri.parse("https://wa.me/${s.whatsapp}")
                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BEPrimaryDark),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BEPrimaryDark)
                    ) { Text(stringResource(R.string.consultar_por_whatsapp), fontWeight = FontWeight.SemiBold) }
                }

                // Selector de personas
                Spacer(Modifier.height(16.dp))
                Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = BESurface)) {
                    Row(Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.personas), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (personas > 1) personas-- }) { Text("−", color = BEPrimary, style = MaterialTheme.typography.titleLarge) }
                            Text("$personas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp))
                            IconButton(
                                onClick = { personas++ },
                                enabled = oferta.cupoMaximo == null || personas < oferta.cupoMaximo
                            ) { Text("+", color = BEPrimary, style = MaterialTheme.typography.titleLarge) }
                        }
                    }
                }

                // Total estimado
                if (s.tienePrecio) {
                    Spacer(Modifier.height(8.dp))
                    Card(shape = RoundedCornerShape(12.dp), colors = CardDefaults.cardColors(containerColor = BEExitoFondo)) {
                        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(stringResource(R.string.subtotal), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = BEPrimaryDark)
                            Text("$${"%,.0f".format(s.precio * personas).replace(",", ".")}",
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BEPrimary)
                        }
                    }
                }

                // Reseñas
                Spacer(Modifier.height(20.dp))
                HorizontalDivider(color = BEBorder)
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stringResource(R.string.resenas), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (reviews.isNotEmpty()) {
                        val avg = reviews.mapNotNull { (it["estrellas"] as? Number)?.toDouble() }.average()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = BEStarColor, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("${"%.1f".format(avg)} (${reviews.size})",
                                style = MaterialTheme.typography.bodySmall, color = BETextMuted)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (reviews.isEmpty()) {
                    Text(stringResource(R.string.todavia_no_hay_resenas_para_esta),
                        style = MaterialTheme.typography.bodyMedium, color = BETextMuted)
                } else {
                    reviews.take(5).forEach { r ->
                        val rVal = (r["estrellas"] as? Number)?.toInt()?.coerceIn(0, 5) ?: 0
                        val comment = r["texto"] as? String
                        val author = r["userName"] as? String ?: stringResource(R.string.usuario)
                        Card(
                            shape = RoundedCornerShape(10.dp),
                            colors = CardDefaults.cardColors(containerColor = BESurfaceVar),
                            elevation = CardDefaults.cardElevation(1.dp),
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(author, style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold, color = BETextPrimary)
                                    Row {
                                        repeat(5) { i ->
                                            Icon(
                                                if (i < rVal) Icons.Default.Star else Icons.Default.StarBorder,
                                                contentDescription = null,
                                                tint = BEStarColor,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                                if (!comment.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(comment, style = MaterialTheme.typography.bodySmall, color = BETextSecond)
                                }
                            }
                        }
                    }
                }

                // Espacio para botón flotante
                Spacer(Modifier.height(120.dp))
            }
        }

        // Botón flotante agregar al carrito
        Column(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()
            .background(BESurface).padding(16.dp)) {
            if (s.tienePrecio) {
                Text(stringResource(R.string.desde), style = MaterialTheme.typography.labelSmall, color = BETextSecond)
                Text(s.precioFormateado, style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold, color = BETextPrimary)
                Text(stringResource(R.string.por_persona), style = MaterialTheme.typography.labelSmall, color = BETextSecond)
                Spacer(Modifier.height(8.dp))
            }

            if (!enCarrito) {
                Button(
                    onClick = {
                        carritoVm.agregarItem(s.paraCarrito(personas))
                        navController.popBackStack()
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)
                ) {
                    Text(stringResource(R.string.agregar_al_carrito), color = Color.White, fontWeight = FontWeight.Bold)
                }
            } else {
                OutlinedButton(
                    onClick = { carritoVm.quitarItem(s.id); navController.popBackStack() },
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BEError)
                ) {
                    Text(stringResource(R.string.en_carrito_quitar), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = BEPrimary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = BETextMuted)
            Text(value, style = MaterialTheme.typography.bodyMedium, color = BETextPrimary, fontWeight = FontWeight.Medium)
        }
    }
}
