package com.example.bairesessence.core.ui.screens.pagos

import androidx.compose.ui.res.stringResource
import com.example.bairesessence.R
import com.example.bairesessence.core.idioma.texto
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.model.rangoLegible
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val BACKEND_URL = "https://baires-essence.web.app"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PagoDetalleScreen(navController: NavController, reservaId: String) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = FirebaseFirestore.getInstance()

    var reserva by remember { mutableStateOf<Map<String, Any>?>(null) }
    var cargando by remember { mutableStateOf(true) }
    var procesando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // Snapshot listener: detecta el cambio de estado cuando el webhook de MP actualiza Firestore
    DisposableEffect(reservaId) {
        val reg = db.collection("reservas").document(reservaId)
            .addSnapshotListener { snap, _ ->
                reserva = snap?.data
                cargando = false
            }
        onDispose { reg.remove() }
    }

    val estado = reserva?.get("estado") as? String ?: ""
    val servicios = reserva?.get("servicios") as? List<*>
    val total = when (val t = reserva?.get("total")) {
        is Double -> t
        is Long   -> t.toDouble()
        else      -> null
    }

    // Pide al backend la URL de pago (Mercado Pago o PayPal) y la abre en una Custom Tab.
    fun iniciarPago(ruta: String, campoUrl: String) {
        scope.launch {
            procesando = true
            error = null
            try {
                val user = FirebaseAuth.getInstance().currentUser
                    ?: throw Exception(texto(R.string.sesion_no_activa))
                val idToken = user.getIdToken(false).await().token
                    ?: throw Exception(texto(R.string.no_se_pudo_obtener_el_token))

                val urlPago = withContext(Dispatchers.IO) {
                    val conn = URL("$BACKEND_URL/$ruta").openConnection() as HttpURLConnection
                    conn.requestMethod = "POST"
                    conn.setRequestProperty("Content-Type", "application/json")
                    conn.setRequestProperty("Authorization", "Bearer $idToken")
                    conn.doOutput = true
                    conn.outputStream.use { out ->
                        out.write(JSONObject().put("reservaId", reservaId).toString().toByteArray())
                    }
                    val code = conn.responseCode
                    val body = (if (code == 200) conn.inputStream else conn.errorStream)
                        ?.bufferedReader()?.readText().orEmpty()
                    if (code != 200) {
                        // El backend explica el motivo en "error" (reserva ajena, no confirmada, etc.)
                        val motivo = runCatching { JSONObject(body).getString("error") }.getOrNull()
                        throw Exception(motivo ?: texto(R.string.error_pagos_codigo, code))
                    }
                    JSONObject(body).getString(campoUrl)
                }

                CustomTabsIntent.Builder()
                    .setShowTitle(true)
                    .build()
                    .launchUrl(context, Uri.parse(urlPago))
            } catch (e: Exception) {
                error = e.message ?: texto(R.string.error_al_conectar_con_el_sistema)
            } finally {
                procesando = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(R.string.confirmar_pago),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BEDark)
            )
        },
        containerColor = BEBackground
    ) { innerPadding ->
        when {
            cargando -> Box(
                Modifier.fillMaxSize().padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = BEPrimary)
            }

            estado == "pagada" -> PagoExitosoContent(
                modifier = Modifier.padding(innerPadding),
                onVerReservas = {
                    navController.navigate("mis_reservas") {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )

            else -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Resumen de la reserva
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = BESurface),
                    elevation = CardDefaults.cardElevation(2.dp)
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text(
                            stringResource(R.string.resumen_de_la_reserva),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = BETextPrimary
                        )
                        Spacer(Modifier.height(12.dp))

                        val checkin  = reserva?.get("checkin")  as? String
                        val checkout = reserva?.get("checkout") as? String
                        if (!checkin.isNullOrBlank() && !checkout.isNullOrBlank()) {
                            InfoRow(label = stringResource(R.string.periodo), value = rangoLegible(checkin, checkout, stringResource(R.string.codigo_idioma)))
                            Spacer(Modifier.height(6.dp))
                        }

                        val email = reserva?.get("email") as? String
                        if (!email.isNullOrBlank()) {
                            InfoRow(label = stringResource(R.string.email), value = email)
                        }

                        if (!servicios.isNullOrEmpty()) {
                            HorizontalDivider(color = BEBorder, modifier = Modifier.padding(vertical = 10.dp))
                            Text(
                                stringResource(R.string.experiencias_incluidas),
                                style = MaterialTheme.typography.labelMedium,
                                color = BETextMuted
                            )
                            Spacer(Modifier.height(6.dp))
                            servicios.filterIsInstance<Map<*, *>>().forEach { s ->
                                val personas = (s["personas"] as? Long)?.toInt() ?: 1
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        "· ${s["title"] ?: stringResource(R.string.experiencia)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BETextSecond,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        "×$personas",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = BETextMuted
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                            }
                        }

                        if (total != null && total > 0) {
                            HorizontalDivider(color = BEBorder, modifier = Modifier.padding(vertical = 10.dp))
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    stringResource(R.string.total_a_pagar),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "${"$"}${"%,.0f".format(total).replace(",", ".")}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = BEPrimary
                                )
                            }
                        }
                    }
                }

                // Aviso si la reserva todavía está pendiente de confirmación
                if (estado == "pendiente") {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = BEWarning.copy(alpha = 0.1f)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.HourglassEmpty, contentDescription = null, tint = BEWarning, modifier = Modifier.size(20.dp))
                            Column {
                                Text(
                                    stringResource(R.string.reserva_pendiente_de_confirmacion),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BEWarning
                                )
                                Text(
                                    stringResource(R.string.el_pago_se_habilitara_cuando_la),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = BETextMuted
                                )
                            }
                        }
                    }
                }

                // Error de pago
                AnimatedVisibility(visible = error != null) {
                    Surface(shape = RoundedCornerShape(10.dp), color = BEError.copy(alpha = 0.1f)) {
                        Text(
                            error.orEmpty(),
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = BEError
                        )
                    }
                }

                // Botones de pago — solo visibles para reservas confirmadas
                if (estado == "confirmada") {
                    Button(
                        onClick = { iniciarPago("createMercadoPagoPreference", "initPoint") },
                        enabled = !procesando,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF009EE3))
                    ) {
                        if (procesando) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(R.string.iniciando_pago), color = Color.White, fontWeight = FontWeight.Bold)
                        } else {
                            Text(
                                stringResource(R.string.pagar_con_mercadopago),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = { iniciarPago("createPaypalOrder", "approveUrl") },
                        enabled = !procesando,
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF003087)),
                        border = androidx.compose.foundation.BorderStroke(1.5.dp, Color(0xFF003087))
                    ) {
                        Text(
                            stringResource(R.string.pagar_con_paypal),
                            color = Color(0xFF003087),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }

                    Text(
                        stringResource(R.string.cargo_pagos),
                        style = MaterialTheme.typography.bodySmall,
                        color = BETextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = BETextMuted)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = BETextPrimary)
    }
}

@Composable
private fun PagoExitosoContent(modifier: Modifier = Modifier, onVerReservas: () -> Unit) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(32.dp)
        ) {
            Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = BEPrimary,
                modifier = Modifier.size(80.dp)
            )
            Text(
                stringResource(R.string.pago_confirmado),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = BETextPrimary
            )
            Text(
                stringResource(R.string.tu_reserva_fue_pagada_exitosamente),
                style = MaterialTheme.typography.bodyMedium,
                color = BETextSecond
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onVerReservas,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)
            ) {
                Text(stringResource(R.string.ver_mis_reservas), color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}
