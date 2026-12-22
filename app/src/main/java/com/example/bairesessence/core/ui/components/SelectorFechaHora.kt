package com.example.bairesessence.core.ui.components

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bairesessence.R
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.model.isoUtc
import com.example.bairesessence.data.model.utcMillis
import java.util.Date

/** Elige un día entre [desde] y [hasta] ("yyyy-MM-dd"). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FechaDialog(actual: String, desde: String, hasta: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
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
            BotonAplicar(enabled = state.selectedDateMillis != null) {
                isoUtc(state.selectedDateMillis?.let(::Date))?.let(onConfirm)
            }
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

/** Elige una hora en formato "HH:mm", el mismo que guarda la web. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HoraDialog(actual: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    val partes = actual.split(":").mapNotNull { it.toIntOrNull() }
    val state = rememberTimePickerState(
        initialHour = partes.getOrNull(0)?.takeIf { it in 0..23 } ?: 10,
        initialMinute = partes.getOrNull(1)?.takeIf { it in 0..59 } ?: 0,
        is24Hour = true
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BESurface,
        text = {
            TimePicker(
                state = state,
                colors = TimePickerDefaults.colors(
                    clockDialColor = BESurfaceVar,
                    selectorColor = BEPrimary,
                    timeSelectorSelectedContainerColor = BEPrimary.copy(0.15f),
                    timeSelectorSelectedContentColor = BEPrimaryDark,
                    timeSelectorUnselectedContainerColor = BESurfaceVar
                )
            )
        },
        confirmButton = { BotonAplicar { onConfirm("%02d:%02d".format(java.util.Locale.US, state.hour, state.minute)) } },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancelar), color = BETextSecond) }
        }
    )
}

@Composable
private fun BotonAplicar(enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)
    ) { Text(stringResource(R.string.aplicar), color = Color.White, fontWeight = FontWeight.Bold) }
}
