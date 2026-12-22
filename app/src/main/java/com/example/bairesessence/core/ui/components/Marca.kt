package com.example.bairesessence.core.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.bairesessence.R
import com.example.bairesessence.core.ui.theme.BEPrimaryLight

// Símbolo y nombre, igual que el logo de la web. Va sobre fondos oscuros.
@Composable
fun Marca(
    modifier: Modifier = Modifier,
    simbolo: Dp = 36.dp,
    estilo: TextStyle = MaterialTheme.typography.titleLarge
) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(
            painterResource(R.drawable.logo_marca),
            contentDescription = null,
            tint = BEPrimaryLight,
            modifier = Modifier.size(simbolo)
        )
        Spacer(Modifier.width(10.dp))
        Text("Baires Essence", style = estilo, color = Color.White, fontWeight = FontWeight.Bold)
    }
}
