package com.example.bairesessence.core.ui.components

import androidx.annotation.StringRes
import com.example.bairesessence.R

/** Nombre visible de cada estado de una reserva (ver README, "Estados"). */
@StringRes
fun etiquetaEstado(estado: String): Int = when (estado) {
    "confirmada_usuario" -> R.string.esperando_seller
    "confirmada" -> R.string.confirmada
    "pagada" -> R.string.pagada
    "cancelada" -> R.string.cancelada
    "finalizada" -> R.string.finalizada
    else -> R.string.pendiente
}
