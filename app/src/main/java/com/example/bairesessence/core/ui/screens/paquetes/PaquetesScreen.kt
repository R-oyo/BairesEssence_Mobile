package com.example.bairesessence.core.ui.screens.paquetes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.example.bairesessence.R
import com.example.bairesessence.core.ui.components.BottomBar
import com.example.bairesessence.core.ui.screens.reservas.pesos
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.firebase.FirestoreRepository
import com.example.bairesessence.data.model.Paquete
import com.example.bairesessence.data.model.Servicio
import com.example.bairesessence.data.model.conDescuento
import com.example.bairesessence.data.model.diasNecesarios

/** Los paquetes de Baires Essence y, abajo, uno por agencia con todas sus actividades. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaquetesScreen(navController: NavController) {
    var paquetes by remember { mutableStateOf(listOf<Pair<Paquete, List<Servicio>>>()) }
    var cargando by remember { mutableStateOf(true) }
    var fetchError by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        runCatching { FirestoreRepository.fetchPaquetes() }
            .onSuccess { paquetes = it }
            .onFailure { fetchError = true }
        cargando = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.paquetes_especiales), fontWeight = FontWeight.SemiBold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.volver), tint = Color.White)
                    }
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
            fetchError -> Mensaje(Icons.Default.Warning, stringResource(R.string.error_al_cargar_paquetes), Modifier.padding(innerPadding))
            paquetes.isEmpty() -> Mensaje(Icons.Default.AutoAwesome, stringResource(R.string.no_hay_paquetes_disponibles), Modifier.padding(innerPadding))
            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val (agencias, nuestros) = paquetes.partition { (p, _) -> p.companyId.isNotBlank() }
                listOf(
                    Triple(R.string.recomendados_por_baires, R.string.recomendados_por_baires_texto, nuestros),
                    Triple(R.string.todo_lo_de_una_agencia, R.string.todo_lo_de_una_agencia_texto, agencias)
                ).filter { it.third.isNotEmpty() }.forEach { (titulo, texto, lista) ->
                    item {
                        Column(Modifier.padding(top = 4.dp)) {
                            Text(stringResource(titulo), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = BETextPrimary)
                            Text(stringResource(texto), style = MaterialTheme.typography.bodyMedium, color = BETextSecond)
                        }
                    }
                    items(lista, key = { it.first.id }) { (paquete, actividades) ->
                        TarjetaPaquete(paquete, actividades, Modifier.fillMaxWidth()) { navController.navigate("paquete_detalle/${paquete.id}") }
                    }
                }
            }
        }
    }
}

@Composable
private fun Mensaje(icono: ImageVector, texto: String, modifier: Modifier) {
    Column(modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(icono, contentDescription = null, tint = BETextMuted, modifier = Modifier.size(56.dp))
        Spacer(Modifier.height(12.dp))
        Text(texto, style = MaterialTheme.typography.titleMedium, color = BETextSecond, textAlign = TextAlign.Center)
    }
}

/** Foto, contenido y precio con descuento. En "compacta" (Inicio) no lista las actividades. */
@Composable
internal fun TarjetaPaquete(
    paquete: Paquete, actividades: List<Servicio>, modifier: Modifier = Modifier, compacta: Boolean = false, onClick: () -> Unit
) {
    val idioma = stringResource(R.string.codigo_idioma)
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BESurface),
        elevation = CardDefaults.cardElevation(1.dp),
        modifier = modifier
    ) {
        Box {
            AsyncImage(
                model = paquete.imagen.ifBlank { actividades.first().image },
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().height(if (compacta) 120.dp else 160.dp).background(BEBorder)
            )
            Etiqueta(paquete.descuento, Modifier.padding(10.dp))
        }
        Column(Modifier.padding(14.dp)) {
            Text(paquete.nombre(idioma), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BETextPrimary,
                maxLines = if (compacta) 1 else 2, overflow = TextOverflow.Ellipsis)
            if (paquete.agencia.isNotBlank() && !compacta) Text(stringResource(R.string.paquete_de, paquete.agencia),
                style = MaterialTheme.typography.bodyMedium, color = BETextSecond)
            val dias = remember(actividades) { diasNecesarios(actividades) }
            Text(
                pluralStringResource(R.plurals.n_actividades, actividades.size, actividades.size) + " · " +
                    pluralStringResource(R.plurals.desde_n_dias, dias, dias),
                style = MaterialTheme.typography.bodyMedium, color = BETextSecond
            )
            if (!compacta) {
                Spacer(Modifier.height(8.dp))
                actividades.forEach {
                    Text("• " + it.titulo(idioma), style = MaterialTheme.typography.bodyMedium, color = BETextPrimary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(10.dp))
            PrecioPaquete(paquete, actividades)
        }
    }
}

@Composable
internal fun Etiqueta(descuento: Int, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(99.dp), color = BESol) {
        Text("−$descuento%", Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = BEDark)
    }
}

/** Precio de lista tachado y precio final, por persona o para el grupo. */
@Composable
internal fun PrecioPaquete(paquete: Paquete, actividades: List<Servicio>, personas: Int = 1) {
    val lista = actividades.sumOf { it.precio } * personas
    val final = actividades.sumOf { conDescuento(it.precio, paquete.descuento) } * personas
    Text(buildAnnotatedString {
        withStyle(SpanStyle(color = BETextSecond, textDecoration = TextDecoration.LineThrough)) { append(pesos(lista)) }
        append("  ")
        withStyle(MaterialTheme.typography.titleLarge.toSpanStyle().copy(color = BETextPrimary, fontWeight = FontWeight.Bold)) { append(pesos(final)) }
        append("  ")
        withStyle(SpanStyle(color = BETextSecond)) {
            append(if (personas == 1) stringResource(R.string.por_persona) else pluralStringResource(R.plurals.n_personas, personas, personas))
        }
    }, style = MaterialTheme.typography.bodyMedium)
}
