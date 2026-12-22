package com.example.bairesessence.core.ui.components

import androidx.compose.ui.res.stringResource
import com.example.bairesessence.R
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.model.hoyIso
import com.example.bairesessence.data.model.isoUtc
import com.example.bairesessence.data.model.rangoLegible
import com.example.bairesessence.data.model.utcMillis
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateRangePickerDialog(
    initialCheckin: String = "",
    initialCheckout: String = "",
    onConfirm: (checkin: String, checkout: String) -> Unit,
    onDismiss: () -> Unit,
    onClearDates: (() -> Unit)? = null
) {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    // Igual que la web (min={hoy} en el date picker): no se puede elegir
    // una fecha de check-in/check-out anterior a hoy.
    // El día es el del teléfono: en UTC, de noche ya es mañana.
    val hoyUtcMillis = remember { utcMillis(hoyIso())!! }
    val selectableDates = remember(hoyUtcMillis) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis >= hoyUtcMillis
        }
    }

    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = runCatching { fmt.parse(initialCheckin)?.time }.getOrNull(),
        initialSelectedEndDateMillis = runCatching { fmt.parse(initialCheckout)?.time }.getOrNull(),
        selectableDates = selectableDates
    )

    // Igual que la web (checkout <= checkin -> error): el picker de Material3
    // permite elegir el mismo día para check-in y check-out, así que lo
    // bloqueamos acá además de restringir fechas pasadas con selectableDates.
    val canConfirm = state.selectedStartDateMillis != null && state.selectedEndDateMillis != null &&
        state.selectedEndDateMillis!! > state.selectedStartDateMillis!!

    val colores = DatePickerDefaults.colors(
        containerColor = BESurface,
        titleContentColor = BETextPrimary,
        headlineContentColor = BETextPrimary,
        selectedDayContainerColor = BEPrimary,
        todayDateBorderColor = BEPrimary,
        dayInSelectionRangeContainerColor = BEPrimary.copy(alpha = 0.15f)
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(
                onClick = {
                    val start = state.selectedStartDateMillis
                    val end = state.selectedEndDateMillis
                    if (start != null && end != null) {
                        onConfirm(fmt.format(Date(start)), fmt.format(Date(end)))
                    }
                },
                enabled = canConfirm,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)
            ) {
                Text(stringResource(R.string.aplicar), color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            if (onClearDates != null) {
                TextButton(onClick = onClearDates) {
                    Text(stringResource(R.string.quitar_fechas), color = BETextMuted)
                }
            } else {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancelar), color = BETextSecond)
                }
            }
        },
        colors = colores,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        DateRangePicker(
            state = state,
            modifier = Modifier.heightIn(max = 500.dp),
            title = null,
            // Siempre en un renglón: el título de Material cambia de alto al elegir la
            // llegada, corre el calendario y el segundo toque cae en otro día
            headline = {
                val idioma = stringResource(R.string.codigo_idioma)
                @Composable fun dia(millis: Long?, vacio: Int) =
                    isoUtc(millis?.let(::Date))?.let { rangoLegible(it, null, idioma) } ?: stringResource(vacio)
                Text(
                    dia(state.selectedStartDateMillis, R.string.llegada) + " – " + dia(state.selectedEndDateMillis, R.string.salida),
                    Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1
                )
            },
            showModeToggle = false,
            colors = colores
        )
    }
}
