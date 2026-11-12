package com.example.bairesessence.core.ui.screens.perfil

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import com.example.bairesessence.core.navigation.Screen
import com.example.bairesessence.core.ui.components.BottomBar
import com.example.bairesessence.data.firebase.FirestoreRepository
import kotlinx.coroutines.launch
import com.example.bairesessence.core.ui.theme.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.storage.FirebaseStorage

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PerfilScreen(navController: NavController) {
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val user = auth.currentUser
    val userId = user?.uid

    var fullName by remember { mutableStateOf(user?.displayName ?: "") }
    var photoUrl by remember { mutableStateOf(user?.photoUrl?.toString()) }
    var subiendoFoto by remember { mutableStateOf(false) }
    var cargando by remember { mutableStateOf(true) }

    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null || userId == null) return@rememberLauncherForActivityResult
        subiendoFoto = true
        val ref = FirebaseStorage.getInstance().reference.child("profiles/$userId/avatar.jpg")
        ref.putFile(uri).continueWithTask { ref.downloadUrl }
            .addOnSuccessListener { downloadUri: android.net.Uri ->
                photoUrl = downloadUri.toString()
                user?.updateProfile(UserProfileChangeRequest.Builder().setPhotoUri(downloadUri).build())
                db.collection("users").document(userId).set(mapOf("photoUrl" to downloadUri.toString()), SetOptions.merge())
                subiendoFoto = false
            }
            .addOnFailureListener { subiendoFoto = false }
    }
    var guardando by remember { mutableStateOf(false) }
    var guardado by remember { mutableStateOf(false) }

    // Stats
    var totalReservas by remember { mutableStateOf(0) }
    var confirmadas by remember { mutableStateOf(0) }
    var pendientes by remember { mutableStateOf(0) }

    val scope = rememberCoroutineScope()
    var familia by remember { mutableStateOf(listOf<Map<String, Any>>()) }
    var cargandoFamilia by remember { mutableStateOf(true) }
    var mostrarAgregarFamiliar by remember { mutableStateOf(false) }
    var mostrarContacto by remember { mutableStateOf(false) }
    var mostrarQueja by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }
    // Experiencias que reservó (id, título): sobre esas puede reclamar
    var experiencias by remember { mutableStateOf(listOf<Pair<String, String>>()) }

    LaunchedEffect(userId) {
        if (userId != null) {
            familia = runCatching { FirestoreRepository.fetchFamilia(userId) }.getOrDefault(emptyList())
        }
        cargandoFamilia = false
    }

    LaunchedEffect(userId) {
        if (userId != null) {
            // Load profile
            db.collection("users").document(userId).get()
                .addOnSuccessListener { doc ->
                    fullName = doc.getString("fullname") ?: user?.displayName ?: ""
                    cargando = false
                }
                .addOnFailureListener { cargando = false }

            // Load stats
            db.collection("reservas")
                .whereEqualTo("userId", userId)
                .get()
                .addOnSuccessListener { snap ->
                    totalReservas = snap.size()
                    confirmadas = snap.documents.count { (it.getString("estado") ?: "") in listOf("confirmada", "pagada", "finalizada") }
                    pendientes = snap.documents.count { it.getString("estado") == "pendiente" }
                    experiencias = snap.documents
                        .flatMap { (it.get("servicios") as? List<*>).orEmpty() }
                        .mapNotNull { s ->
                            val m = s as? Map<*, *>
                            (m?.get("id") as? String)?.let { id -> id to (m["title"] as? String ?: id) }
                        }
                        .distinctBy { it.first }
                }
                .addOnFailureListener { /* stats stay at 0 on error */ }
        } else { cargando = false }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Mi Perfil", fontWeight = FontWeight.SemiBold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { navController.navigate(Screen.MisReservas.route) }) {
                        Icon(Icons.AutoMirrored.Filled.ListAlt, contentDescription = "Mis Reservas", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BEDark)
            )
        },
        bottomBar = { BottomBar(navController) },
        containerColor = BEBackground
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Avatar con opción de cambiar foto
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Box(contentAlignment = Alignment.BottomEnd) {
                    Box(
                        Modifier.size(88.dp).clip(CircleShape)
                            .background(BEPrimary)
                            .border(2.dp, BEPrimary, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (photoUrl != null) {
                            AsyncImage(
                                model = photoUrl,
                                contentDescription = "Foto de perfil",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Text(
                                (user?.displayName?.firstOrNull() ?: user?.email?.firstOrNull() ?: 'U')
                                    .uppercaseChar().toString(),
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White, fontWeight = FontWeight.Bold
                            )
                        }
                        if (subiendoFoto) {
                            Box(Modifier.fillMaxSize().background(Color.Black.copy(0.5f)), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = BEPrimary, modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                            }
                        }
                    }
                    Box(
                        Modifier.size(28.dp).clip(CircleShape).background(BEPrimary)
                            .clickable(enabled = !subiendoFoto) { imagePickerLauncher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = "Cambiar foto", tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Stats row (TripAdvisor profile style)
            if (totalReservas > 0 || !cargando) {
                Card(shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = BESurface),
                    elevation = CardDefaults.cardElevation(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        StatItem(value = totalReservas.toString(), label = "Reservas")
                        VerticalDivider(modifier = Modifier.height(40.dp), color = BEBorder)
                        StatItem(value = confirmadas.toString(), label = "Confirmadas")
                        VerticalDivider(modifier = Modifier.height(40.dp), color = BEBorder)
                        StatItem(value = pendientes.toString(), label = "Pendientes")
                    }
                }
            }

            // Email (read-only)
            OutlinedTextField(
                value = user?.email ?: "",
                onValueChange = {},
                readOnly = true, enabled = false,
                label = { Text("Email") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    disabledBorderColor = BEBorder,
                    disabledTextColor = BETextSecond,
                    disabledLabelColor = BETextMuted
                )
            )

            // Name (editable)
            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it; guardado = false },
                label = { Text("Nombre completo") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder
                )
            )

            if (guardado) {
                Surface(shape = RoundedCornerShape(8.dp), color = BEPrimary.copy(0.1f)) {
                    Text("Perfil actualizado correctamente",
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        color = BEPrimaryDark, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Button(
                onClick = {
                    if (userId != null && fullName.isNotBlank()) {
                        guardando = true
                        db.collection("users").document(userId)
                            .set(mapOf("fullname" to fullName.trim(),
                                "email" to (user?.email ?: "")), SetOptions.merge())
                            .addOnSuccessListener { guardando = false; guardado = true }
                            .addOnFailureListener { guardando = false }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                enabled = !guardando && !cargando && fullName.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)
            ) {
                if (guardando) CircularProgressIndicator(color = Color.White,
                    modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text("Guardar cambios", color = Color.White, fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = { navController.navigate(Screen.MisReservas.route) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BEPrimary),
                border = androidx.compose.foundation.BorderStroke(1.dp, BEPrimary.copy(0.5f))
            ) { Text("Ver mis reservas", fontWeight = FontWeight.SemiBold) }

            HorizontalDivider(color = BEBorder)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Grupo Familiar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { mostrarAgregarFamiliar = true }) { Text("+ Agregar", color = BEPrimary) }
            }
            if (cargandoFamilia) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = BEPrimary, strokeWidth = 2.dp)
            } else if (familia.isEmpty()) {
                Text("Todavía no agregaste familiares.", style = MaterialTheme.typography.bodyMedium, color = BETextMuted)
            } else {
                familia.forEach { f ->
                    Card(shape = RoundedCornerShape(10.dp), colors = CardDefaults.cardColors(containerColor = BESurfaceVar),
                        elevation = CardDefaults.cardElevation(1.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(f["nombre"] as? String ?: "", fontWeight = FontWeight.SemiBold,
                                    color = BETextPrimary, style = MaterialTheme.typography.bodyMedium)
                                val rel = f["relacion"] as? String
                                if (!rel.isNullOrBlank()) Text(rel, style = MaterialTheme.typography.bodySmall, color = BETextSecond)
                                val dni = f["dni"] as? String
                                if (!dni.isNullOrBlank()) Text("DNI: $dni", style = MaterialTheme.typography.bodySmall, color = BETextMuted)
                            }
                            IconButton(onClick = {
                                val fId = f["id"] as? String ?: return@IconButton
                                scope.launch {
                                    runCatching { FirestoreRepository.eliminarFamiliar(userId!!, fId) }
                                        .onSuccess { familia = familia.filter { it["id"] != fId } }
                                }
                            }) { Icon(Icons.Default.Delete, null, tint = BEError, modifier = Modifier.size(20.dp)) }
                        }
                    }
                }
            }

            HorizontalDivider(color = BEBorder)

            OutlinedButton(
                onClick = { mostrarContacto = true },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BEPrimary),
                border = androidx.compose.foundation.BorderStroke(1.dp, BEPrimary.copy(0.5f))
            ) { Text("Contactar a Baires Essence", fontWeight = FontWeight.SemiBold) }
            OutlinedButton(
                onClick = { mostrarQueja = true },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BEPrimary),
                border = androidx.compose.foundation.BorderStroke(1.dp, BEPrimary.copy(0.5f))
            ) { Text("Enviar una queja o reclamo", fontWeight = FontWeight.SemiBold) }
            aviso?.let { Text(it, color = BESuccess, style = MaterialTheme.typography.bodySmall) }

            OutlinedButton(
                onClick = {
                    auth.signOut()
                    navController.navigate(Screen.Landing.route) { popUpTo(0) { inclusive = true } }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BEError),
                border = androidx.compose.foundation.BorderStroke(1.dp, BEError.copy(0.4f))
            ) { Text("Cerrar sesión", fontWeight = FontWeight.SemiBold) }
        }
    }

    if (mostrarAgregarFamiliar) {
        AgregarFamiliarDialog(
            onDismiss = { mostrarAgregarFamiliar = false },
            onConfirm = { data ->
                scope.launch {
                    val id = FirestoreRepository.agregarFamiliar(userId!!, data)
                    if (id != null) familia = familia + (data.toMutableMap().apply { put("id", id) })
                    mostrarAgregarFamiliar = false
                }
            }
        )
    }

    if (mostrarContacto) {
        MensajeDialog(
            titulo = "Contacto",
            ayuda = "Escribinos tu consulta. Te respondemos al email de tu cuenta.",
            etiqueta = "Mensaje",
            onDismiss = { mostrarContacto = false },
            onSend = { mensaje ->
                FirestoreRepository.sendConsulta(fullName.trim(), user?.email ?: "", mensaje)
                mostrarContacto = false
                aviso = "Consulta enviada. Te respondemos por email."
            }
        )
    }

    if (mostrarQueja && userId != null) {
        QuejaDialog(
            experiencias = experiencias,
            onDismiss = { mostrarQueja = false },
            onSend = { categoria, servicio, descripcion ->
                FirestoreRepository.sendQueja(
                    userId, user?.email ?: "", fullName.trim(), categoria, descripcion,
                    servicio?.first, servicio?.second
                )
                mostrarQueja = false
                aviso = "Recibimos tu queja. La va a revisar el equipo de Baires Essence."
            }
        )
    }
}

// Mismas claves que la web y que firestore.rules
private val CATEGORIAS_QUEJA = listOf(
    "experiencia" to "Experiencia",
    "pago"        to "Pago",
    "atencion"    to "Atención",
    "aplicacion"  to "Sitio o aplicación",
    "otro"        to "Otro"
)
private val QUEJA_GENERAL = "" to "Queja general"

@Composable
private fun QuejaDialog(
    experiencias: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSend: suspend (categoria: String, servicio: Pair<String, String>?, descripcion: String) -> Unit
) {
    var categoria by remember { mutableStateOf(CATEGORIAS_QUEJA.first()) }
    var servicio by remember { mutableStateOf(QUEJA_GENERAL) }
    MensajeDialog(
        titulo = "Queja o reclamo",
        ayuda = "La recibe el equipo de Baires Essence, no el prestador.",
        etiqueta = "Descripción",
        onDismiss = onDismiss,
        onSend = { onSend(categoria.first, servicio.takeIf { it != QUEJA_GENERAL }, it) }
    ) {
        Desplegable("Categoría", CATEGORIAS_QUEJA, categoria) { categoria = it }
        Desplegable("Experiencia (opcional)", listOf(QUEJA_GENERAL) + experiencias, servicio) { servicio = it }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Desplegable(
    label: String,
    opciones: List<Pair<String, String>>,
    seleccion: Pair<String, String>,
    onSelect: (Pair<String, String>) -> Unit
) {
    var abierto by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = abierto, onExpandedChange = { abierto = it }) {
        OutlinedTextField(value = seleccion.second, onValueChange = {}, readOnly = true, singleLine = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = abierto) },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            shape = RoundedCornerShape(10.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder))
        ExposedDropdownMenu(expanded = abierto, onDismissRequest = { abierto = false }) {
            opciones.forEach { opcion ->
                DropdownMenuItem(text = { Text(opcion.second) }, onClick = { onSelect(opcion); abierto = false })
            }
        }
    }
}

// Diálogo con un campo de texto largo; "campos" agrega controles arriba del texto.
@Composable
private fun MensajeDialog(
    titulo: String,
    ayuda: String,
    etiqueta: String,
    onDismiss: () -> Unit,
    onSend: suspend (String) -> Unit,
    campos: @Composable ColumnScope.() -> Unit = {}
) {
    var mensaje by remember { mutableStateOf("") }
    var enviando by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = { if (!enviando) onDismiss() }, containerColor = BESurface,
        title = { Text(titulo, fontWeight = FontWeight.Bold, color = BETextPrimary) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(ayuda, style = MaterialTheme.typography.bodySmall, color = BETextSecond)
                error?.let { Text(it, color = BEError, style = MaterialTheme.typography.bodySmall) }
                campos()
                // 2000: el máximo que aceptan las reglas para una queja
                OutlinedTextField(value = mensaje, onValueChange = { mensaje = it.take(2000); error = null },
                    label = { Text(etiqueta) }, minLines = 4, modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder))
            }
        },
        confirmButton = {
            Button(enabled = !enviando, onClick = {
                if (mensaje.isBlank()) { error = "Escribí un mensaje."; return@Button }
                enviando = true
                scope.launch {
                    runCatching { onSend(mensaje.trim()) }
                        .onFailure { error = "No se pudo enviar. Probá de nuevo."; enviando = false }
                }
            }, shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)) {
                Text(if (enviando) "Enviando..." else "Enviar", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !enviando) { Text("Cancelar", color = BETextSecond) } }
    )
}


@Composable
private fun AgregarFamiliarDialog(onDismiss: () -> Unit, onConfirm: (Map<String, Any>) -> Unit) {
    var nombre by remember { mutableStateOf("") }
    var dni by remember { mutableStateOf("") }
    var fechaNacimiento by remember { mutableStateOf("") }
    var relacion by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = BESurface,
        title = { Text("Agregar familiar", fontWeight = FontWeight.Bold, color = BETextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                error?.let { Text(it, color = BEError, style = MaterialTheme.typography.bodySmall) }
                OutlinedTextField(value = nombre, onValueChange = { nombre = it; error = null },
                    label = { Text("Nombre completo") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder))
                OutlinedTextField(value = dni, onValueChange = { dni = it },
                    label = { Text("DNI / Pasaporte") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder))
                OutlinedTextField(value = fechaNacimiento, onValueChange = { fechaNacimiento = it },
                    label = { Text("Fecha nacimiento (dd/MM/yyyy)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder))
                OutlinedTextField(value = relacion, onValueChange = { relacion = it },
                    label = { Text("Relación (Cónyuge, Hijo/a…)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder))
            }
        },
        confirmButton = {
            Button(onClick = {
                if (nombre.isBlank()) { error = "El nombre es obligatorio."; return@Button }
                onConfirm(mapOf("nombre" to nombre.trim(), "dni" to dni.trim(), "fechaNacimiento" to fechaNacimiento.trim(), "relacion" to relacion.trim()))
            }, shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)) {
                Text("Agregar", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = BETextSecond) } }
    )
}

@Composable
private fun StatItem(value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold, color = BEPrimary)
        Text(label, style = MaterialTheme.typography.labelSmall, color = BETextMuted)
    }
}
