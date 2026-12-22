package com.example.bairesessence.core.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bairesessence.R
import com.example.bairesessence.core.ui.screens.reservas.BotonPrincipal
import com.example.bairesessence.core.ui.screens.reservas.BotonSecundario
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.firebase.FirestoreRepository
import com.example.bairesessence.data.model.Oferta
import com.example.bairesessence.data.model.isoUtc
import com.example.bairesessence.data.model.rangoLegible
import com.example.bairesessence.data.model.utcMillis
import java.util.Date

/**
 * Día, horario y lugares libres de una actividad; lo usan el carrito y la edición
 * de una reserva. [propios] son los lugares que esta reserva ya ocupa ese día.
 */
@Composable
fun DiaYHorario(
    servicioId: String, oferta: Oferta, checkin: String, checkout: String,
    fecha: String, horario: String, personas: Int, propios: Int = 0,
    onFecha: (String) -> Unit, onHorario: (String) -> Unit
) {
    val dias = oferta.diasPosibles(checkin, checkout)
    if (dias == null) {
        if (checkin.isNotBlank()) Text(stringResource(R.string.no_se_ofrece_en_esas_fechas),
            style = MaterialTheme.typography.bodySmall, color = BEErrorTexto)
        return
    }
    var elige by remember { mutableStateOf("") }
    val lugares by produceState<Int?>(null, servicioId, fecha, oferta.cupoMaximo) {
        value = null
        val tope = oferta.cupoMaximo
        if (fecha.isNotBlank() && tope != null)
            value = runCatching { FirestoreRepository.fetchLugares(servicioId, fecha, tope) }.getOrNull()
    }

    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BotonSecundario(
            if (fecha.isBlank()) stringResource(R.string.elegir_dia)
            else rangoLegible(fecha, null, stringResource(R.string.codigo_idioma)),
            Modifier.weight(1f), onClick = { elige = "dia" })
        if (oferta.horarios.isNotEmpty()) BotonSecundario(
            horario.ifBlank { stringResource(R.string.horario) }, Modifier.weight(1f), onClick = { elige = "hora" })
    }
    lugares?.let { it + propios }?.let { libres ->
        Text(
            if (libres <= 0) stringResource(R.string.sin_lugares_ese_dia)
            else pluralStringResource(R.plurals.quedan_lugares, libres, libres),
            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
            color = if (libres < personas) BEErrorTexto else BEExitoTexto
        )
    }

    when (elige) {
        "dia" -> FechaDialog(fecha, dias.first, dias.second, onConfirm = { onFecha(it); elige = "" }, onDismiss = { elige = "" })
        "hora" -> HorarioDialog(oferta.horarios, horario, onConfirm = { onHorario(it); elige = "" }, onDismiss = { elige = "" })
    }
}

/** Elige un día entre [desde] y [hasta] ("yyyy-MM-dd"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FechaDialog(actual: String, desde: String, hasta: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val dias = remember(desde, hasta) {
        val min = utcMillis(desde) ?: Long.MIN_VALUE
        val max = utcMillis(hasta) ?: Long.MAX_VALUE
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis in min..max
        }
    }
    val inicial = utcMillis(actual)?.takeIf(dias::isSelectableDate)
    val state = rememberDatePickerState(
        initialSelectedDateMillis = inicial,
        initialDisplayedMonthMillis = inicial ?: utcMillis(desde),
        selectableDates = dias
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = { isoUtc(state.selectedDateMillis?.let(::Date))?.let(onConfirm) },
                enabled = state.selectedDateMillis != null,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)
            ) { Text(stringResource(R.string.aplicar), color = Color.White, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancelar), color = BETextSecond) }
        },
        colors = DatePickerDefaults.colors(containerColor = BESurface)
    ) {
        DatePicker(
            state = state,
            showModeToggle = false,
            colors = DatePickerDefaults.colors(
                containerColor = BESurface,
                selectedDayContainerColor = BEPrimary,
                todayDateBorderColor = BEPrimary,
                todayContentColor = BEPrimary
            )
        )
    }
}

/** Elige uno de los horarios de inicio; se aplica al tocarlo. */
@Composable
private fun HorarioDialog(horarios: List<String>, actual: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BESurface,
        title = { Text(stringResource(R.string.elegir_horario), fontWeight = FontWeight.Bold, color = BETextPrimary) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                horarios.chunked(3).forEach { fila ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        fila.forEach { h ->
                            if (h == actual) BotonPrincipal(h, Modifier.weight(1f)) { onConfirm(h) }
                            else BotonSecundario(h, Modifier.weight(1f), onClick = { onConfirm(h) })
                        }
                        repeat(3 - fila.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancelar), color = BETextSecond) }
        }
    )
}
