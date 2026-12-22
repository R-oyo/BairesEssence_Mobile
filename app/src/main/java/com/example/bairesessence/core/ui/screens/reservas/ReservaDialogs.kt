package com.example.bairesessence.core.ui.screens.reservas

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bairesessence.R
import com.example.bairesessence.core.ui.components.FechaDialog
import com.example.bairesessence.core.ui.components.HoraDialog
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.model.hoyIso
import com.example.bairesessence.data.model.rangoLegible
import com.example.bairesessence.data.model.tieneFecha

// Mismo esquema que el "pasajeros[]" de la web (titular en el índice 0 +
// acompañantes, cada uno con nombre/dni/fechaNacimiento).
@Composable
internal fun PasajerosNombradosDialog(
    pasajeros: List<Map<String, Any>>,
    onDismiss: () -> Unit,
    onConfirm: (List<Map<String, Any>>) -> Unit
) {
    var nombres by remember { mutableStateOf(pasajeros.map { it["nombre"] as? String ?: "" }) }
    var dnis by remember { mutableStateOf(pasajeros.map { it["dni"] as? String ?: "" }) }
    var fechas by remember { mutableStateOf(pasajeros.map { it["fechaNacimiento"] as? String ?: "" }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BESurface,
        title = { Text(stringResource(R.string.pasajeros), fontWeight = FontWeight.Bold, color = BETextPrimary) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                nombres.indices.forEach { i ->
                    Card(shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = BESurfaceVar),
                        modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(if (i == 0) stringResource(R.string.titular) else stringResource(R.string.acompanante_n, i),
                                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = BETextMuted)
                                if (i != 0) {
                                    TextButton(
                                        onClick = {
                                            nombres = nombres.toMutableList().also { it.removeAt(i) }
                                            dnis = dnis.toMutableList().also { it.removeAt(i) }
                                            fechas = fechas.toMutableList().also { it.removeAt(i) }
                                        },
                                        colors = ButtonDefaults.textButtonColors(contentColor = BEError)
                                    ) { Text(stringResource(R.string.quitar), style = MaterialTheme.typography.labelSmall) }
                                }
                            }
                            OutlinedTextField(
                                value = nombres[i],
                                onValueChange = { v -> nombres = nombres.toMutableList().also { it[i] = v } },
                                label = { Text(stringResource(R.string.nombre_completo)) }, singleLine = true,
                                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder)
                            )
                            OutlinedTextField(
                                value = dnis[i],
                                onValueChange = { v -> dnis = dnis.toMutableList().also { it[i] = v } },
                                label = { Text(stringResource(R.string.dni_pasaporte)) }, singleLine = true,
                                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder)
                            )
                            OutlinedTextField(
                                value = fechas[i],
                                onValueChange = { v -> fechas = fechas.toMutableList().also { it[i] = v } },
                                label = { Text(stringResource(R.string.fecha_nacimiento_dd_mm_yyyy)) }, singleLine = true,
                                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder)
                            )
                        }
                    }
                }
                TextButton(
                    onClick = { nombres = nombres + ""; dnis = dnis + ""; fechas = fechas + "" },
                    colors = ButtonDefaults.textButtonColors(contentColor = BEPrimary)
                ) { Text(stringResource(R.string.agregar_pasajero)) }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val actualizados = nombres.indices.map { i ->
                        mapOf(
                            "nombre" to nombres[i].trim(),
                            "dni" to dnis[i].trim(),
                            "fechaNacimiento" to fechas[i].trim()
                        )
                    }
                    onConfirm(actualizados)
                },
                enabled = nombres[0].isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)
            ) { Text(stringResource(R.string.guardar), color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancelar), color = BETextSecond) }
        }
    )
}

@Composable
internal fun ExperienciasDialog(
    checkin: String,
    checkout: String,
    servicios: List<Map<String, Any>>,
    onDismiss: () -> Unit,
    onConfirm: (List<Map<String, Any>>) -> Unit
) {
    var personasPorServicio by remember {
        mutableStateOf(servicios.map { (it["personas"] as? Number)?.toInt() ?: 1 })
    }
    var fechas by remember {
        // Una fecha que quedó fuera del viaje se vuelve a pedir
        mutableStateOf(servicios.map { if (tieneFecha(it, checkin, checkout)) it["fecha"] as String else "" })
    }
    var horarios by remember { mutableStateOf(servicios.map { it["horario"] as? String ?: "" }) }
    var eligeFecha by remember { mutableStateOf<Int?>(null) }
    var eligeHora by remember { mutableStateOf<Int?>(null) }
    var eliminados by remember { mutableStateOf(setOf<Int>()) }
    val idioma = stringResource(R.string.codigo_idioma)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BESurface,
        title = { Text(stringResource(R.string.editar_reserva), fontWeight = FontWeight.Bold, color = BETextPrimary) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (servicios.indices.all { it in eliminados }) {
                    Text(stringResource(R.string.no_podes_quitar_todas_las_experiencias),
                        color = BEError, style = MaterialTheme.typography.bodySmall)
                }
                servicios.forEachIndexed { i, svc ->
                    if (i in eliminados) return@forEachIndexed
                    val personas = personasPorServicio.getOrElse(i) { 1 }
                    Card(shape = RoundedCornerShape(10.dp),
                        colors = CardDefaults.cardColors(containerColor = BESurfaceVar),
                        modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(10.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(svc["title"] as? String ?: stringResource(R.string.experiencia),
                                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
                                    color = BETextPrimary, modifier = Modifier.weight(1f))
                                TextButton(
                                    onClick = { eliminados = eliminados + i },
                                    colors = ButtonDefaults.textButtonColors(contentColor = BEError)
                                ) { Text(stringResource(R.string.quitar), style = MaterialTheme.typography.labelSmall) }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.pasajeros_dos_puntos), style = MaterialTheme.typography.bodySmall, color = BETextMuted)
                                IconButton(onClick = {
                                    if (personas > 1)
                                        personasPorServicio = personasPorServicio.toMutableList().also { it[i] = personas - 1 }
                                }) {
                                    Text("−", color = BEPrimary, fontWeight = FontWeight.Bold)
                                }
                                Text("$personas", fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp))
                                IconButton(onClick = {
                                    personasPorServicio = personasPorServicio.toMutableList().also { it[i] = personas + 1 }
                                }) {
                                    Text("+", color = BEPrimary, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BotonSecundario(
                                    if (fechas[i].isBlank()) stringResource(R.string.elegir_dia) else rangoLegible(fechas[i], null, idioma),
                                    Modifier.weight(1f), onClick = { eligeFecha = i })
                                BotonSecundario(
                                    horarios[i].ifBlank { stringResource(R.string.horario) },
                                    Modifier.weight(1f), onClick = { eligeHora = i })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val indicesValidos = servicios.indices.filter { i -> i !in eliminados }
                    val actualizados = indicesValidos.map { originalIdx ->
                        servicios[originalIdx].toMutableMap().apply {
                            put("personas", personasPorServicio.getOrElse(originalIdx) { 1 }.toLong())
                            // Mismos campos que la web
                            if (fechas[originalIdx].isNotBlank()) put("fecha", fechas[originalIdx]) else remove("fecha")
                            if (horarios[originalIdx].isNotBlank()) put("horario", horarios[originalIdx])
                        }
                    }
                    onConfirm(actualizados)
                },
                enabled = servicios.indices.any { it !in eliminados },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)
            ) { Text(stringResource(R.string.guardar), color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancelar), color = BETextSecond) }
        }
    )

    eligeFecha?.let { i ->
        FechaDialog(
            actual = fechas[i],
            desde = maxOf(checkin, hoyIso()), hasta = checkout,
            onConfirm = { f -> fechas = fechas.toMutableList().also { it[i] = f }; eligeFecha = null },
            onDismiss = { eligeFecha = null }
        )
    }
    eligeHora?.let { i ->
        HoraDialog(
            actual = horarios[i],
            onConfirm = { h -> horarios = horarios.toMutableList().also { it[i] = h }; eligeHora = null },
            onDismiss = { eligeHora = null }
        )
    }
}

