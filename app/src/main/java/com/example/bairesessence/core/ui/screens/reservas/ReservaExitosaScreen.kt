package com.example.bairesessence.core.ui.screens.reservas

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.bairesessence.core.navigation.Screen
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.model.ResumenReserva
import com.example.bairesessence.data.model.linkWhatsapp

@Composable
fun ReservaExitosaScreen(navController: NavController, resumen: ResumenReserva?) {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().background(BEDark), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.verticalScroll(rememberScrollState()).padding(32.dp)) {
            Box(Modifier.size(96.dp).clip(CircleShape).background(BESuccess), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(48.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text("¡Recibimos tu reserva!", style = MaterialTheme.typography.headlineMedium,
                color = Color.White, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("Quedó pendiente. En Mis Reservas completá los pasajeros y confirmá tu parte para que el guía la apruebe.",
                style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(0.6f), textAlign = TextAlign.Center)
            // CP9: WhatsApp al guía con los datos de la reserva ya escritos
            resumen?.items?.forEach { item ->
                val personas = if (item.personas == 1) "1 persona" else "${item.personas} personas"
                val link = linkWhatsapp(
                    item.whatsapp,
                    "Hola, acabo de reservar \"${item.title}\" en Baires Essence para $personas " +
                        "(${resumen.checkin} → ${resumen.checkout})."
                ) ?: return@forEach
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        // Sin navegador ni WhatsApp instalados no hay quién abra el link
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF25D366)),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF25D366).copy(0.5f))
                ) { Text("WhatsApp · ${item.title}", maxLines = 1) }
            }
            Spacer(Modifier.height(40.dp))
            Button(
                onClick = { navController.navigate(Screen.MisReservas.route) { popUpTo(Screen.Home.route) } },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)
            ) { Text("Ver mis reservas", color = Color.White, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = { navController.navigate(Screen.Home.route) { popUpTo(Screen.Home.route) { inclusive = true } } },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(0.6f))
            ) { Text("Explorar más experiencias") }
        }
    }
}
