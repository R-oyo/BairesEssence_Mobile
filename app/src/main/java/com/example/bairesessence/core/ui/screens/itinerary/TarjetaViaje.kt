package com.example.bairesessence.core.ui.screens.itinerary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.bairesessence.R
import com.example.bairesessence.core.ui.components.etiquetaEstado
import com.example.bairesessence.core.ui.screens.reservas.tituloDelServicio
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.model.Viaje
import com.example.bairesessence.data.model.diaLegible
import com.example.bairesessence.data.model.rangoLegible

/** Un viaje del itinerario. Al abrirlo muestra las actividades día por día; cada una lleva a su reserva. */
@Composable
internal fun TarjetaViaje(viaje: Viaje, abierto: Boolean, onAbrir: () -> Unit, onReserva: (String) -> Unit) {
    val idioma = stringResource(R.string.codigo_idioma)
    val agenda = viaje.agenda
    val cantidad = agenda.sumOf { it.second.size }
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = BESurface),
        elevation = CardDefaults.cardElevation(1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onAbrir).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = agenda.firstOrNull()?.second?.firstOrNull()?.servicio?.get("image"),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(10.dp)).background(BEBorder)
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.viaje_de, rangoLegible(viaje.checkin, viaje.checkout, idioma)),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = BETextPrimary)
                Text(
                    pluralStringResource(R.plurals.n_actividades, cantidad, cantidad) + " · " +
                        pluralStringResource(R.plurals.n_reservas, viaje.reservas.size, viaje.reservas.size),
                    style = MaterialTheme.typography.bodyMedium, color = BETextSecond
                )
            }
            Icon(if (abierto) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                stringResource(if (abierto) R.string.cerrar_viaje else R.string.abrir_viaje), tint = BETextSecond)
        }
        AnimatedVisibility(abierto) {
            Column(Modifier.padding(bottom = 8.dp)) {
                HorizontalDivider(color = BEBorder)
                agenda.forEach { (fecha, actividades) ->
                    Text(
                        if (fecha.isBlank()) stringResource(R.string.falta_elegir_dia) else diaLegible(fecha, idioma),
                        Modifier.padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 2.dp),
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        color = if (fecha.isBlank()) BEAvisoTexto else BETextPrimary
                    )
                    actividades.forEach { (servicio, reserva) ->
                        Row(Modifier.fillMaxWidth().clickable { (reserva["id"] as? String)?.let(onReserva) }
                            .heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 8.dp)) {
                            Text((servicio["horario"] as? String)?.takeIf { it.isNotBlank() } ?: "—", Modifier.width(56.dp),
                                style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = BEPrimaryDark)
                            Column(Modifier.weight(1f)) {
                                Text(tituloDelServicio(servicio), style = MaterialTheme.typography.bodyLarge, color = BETextPrimary)
                                Text(stringResource(etiquetaEstado(reserva["estado"] as? String ?: "pendiente")),
                                    style = MaterialTheme.typography.bodyMedium, color = BETextSecond)
                            }
                        }
                    }
                }
            }
        }
    }
}
