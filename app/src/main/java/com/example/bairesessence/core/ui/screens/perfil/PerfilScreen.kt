package com.example.bairesessence.core.ui.screens.perfil

import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.example.bairesessence.R
import com.example.bairesessence.core.idioma.texto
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
import com.example.bairesessence.core.ui.components.SelectorIdioma
import com.example.bairesessence.data.model.Viajero
import com.example.bairesessence.data.model.fechaEscrita
import com.example.bairesessence.data.model.fechaIso
import com.example.bairesessence.data.firebase.FirestoreRepository
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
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
    // Lo que se ve al guardar: que salió bien (con cuántas reservas completó) o que falló
    var guardado by remember { mutableStateOf<Int?>(null) }
    var errorAlGuardar by remember { mutableStateOf<String?>(null) }
    var dni by remember { mutableStateOf("") }
    var nacimiento by remember { mutableStateOf("") } // dd/mm/aaaa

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
            runCatching { FirestoreRepository.fetchViajero(userId) }.onSuccess {
                dni = it.dni
                nacimiento = fechaEscrita(it.fechaNacimiento)
            }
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
                title = { Text(stringResource(R.string.mi_perfil), fontWeight = FontWeight.SemiBold, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, null, tint = Color.White)
                    }
                },
                actions = {
                    IconButton(onClick = { navController.navigate(Screen.MisReservas.route) }) {
                        Icon(Icons.AutoMirrored.Filled.ListAlt, contentDescription = stringResource(R.string.mis_reservas), tint = Color.White)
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
                                contentDescription = stringResource(R.string.foto_de_perfil),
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
                        Icon(Icons.Default.CameraAlt, contentDescription = stringResource(R.string.cambiar_foto), tint = Color.White, modifier = Modifier.size(16.dp))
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
                        StatItem(value = totalReservas.toString(), label = stringResource(R.string.reservas))
                        VerticalDivider(modifier = Modifier.height(40.dp), color = BEBorder)
                        StatItem(value = confirmadas.toString(), label = stringResource(R.string.confirmadas))
                        VerticalDivider(modifier = Modifier.height(40.dp), color = BEBorder)
                        StatItem(value = pendientes.toString(), label = stringResource(R.string.pendientes))
                    }
                }
            }

            // Idioma preferido (RF-02): queda en el perfil y en este teléfono
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.idioma_app), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                SelectorIdioma()
            }

            // Email (read-only)
            OutlinedTextField(
                value = user?.email ?: "",
                onValueChange = {},
                readOnly = true, enabled = false,
                label = { Text(stringResource(R.string.email)) },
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
                onValueChange = { fullName = it; guardado = null },
                label = { Text(stringResource(R.string.nombre_completo)) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder
                )
            )

            // DNI y fecha de nacimiento: completan al titular de cada reserva
            Text(stringResource(R.string.ayuda_datos_viajero), style = MaterialTheme.typography.bodyMedium, color = BETextSecond)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = dni,
                    onValueChange = { dni = it; guardado = null },
                    label = { Text(stringResource(R.string.documento)) }, singleLine = true,
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder)
                )
                OutlinedTextField(
                    value = nacimiento,
                    onValueChange = { nacimiento = it; guardado = null; errorAlGuardar = null },
                    label = { Text(stringResource(R.string.nacimiento)) }, singleLine = true,
                    placeholder = { Text(stringResource(R.string.formato_fecha)) },
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder)
                )
            }

            errorAlGuardar?.let { Text(it, color = BEErrorTexto, style = MaterialTheme.typography.bodyMedium) }
            guardado?.let { completadas ->
                Surface(shape = RoundedCornerShape(8.dp), color = BEPrimary.copy(0.1f)) {
                    Text(stringResource(R.string.perfil_actualizado_correctamente) +
                        if (completadas > 0) " " + pluralStringResource(R.plurals.completamos_n_reservas, completadas, completadas) else "",
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        color = BEPrimaryDark, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Button(
                onClick = {
                    val fecha = if (nacimiento.isBlank()) "" else fechaIso(nacimiento)
                    if (fecha == null) errorAlGuardar = texto(R.string.fecha_de_nacimiento_invalida)
                    else if (userId != null && fullName.isNotBlank()) scope.launch {
                        guardando = true
                        errorAlGuardar = null
                        runCatching {
                            db.collection("users").document(userId)
                                .set(mapOf("fullname" to fullName.trim(), "email" to (user?.email ?: "")), SetOptions.merge()).await()
                            FirestoreRepository.guardarViajero(userId, Viajero(dni.trim(), fecha)).size
                        }.onSuccess { guardado = it }
                            .onFailure { errorAlGuardar = texto(R.string.no_se_pudieron_guardar_tus_datos) }
                        guardando = false
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                enabled = !guardando && !cargando && fullName.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)
            ) {
                if (guardando) CircularProgressIndicator(color = Color.White,
                    modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                else Text(stringResource(R.string.guardar_cambios), color = Color.White, fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = { navController.navigate(Screen.MisReservas.route) },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BEPrimary),
                border = androidx.compose.foundation.BorderStroke(1.dp, BEPrimary.copy(0.5f))
            ) { Text(stringResource(R.string.ver_mis_reservas), fontWeight = FontWeight.SemiBold) }

            HorizontalDivider(color = BEBorder)
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.grupo_familiar), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                TextButton(onClick = { mostrarAgregarFamiliar = true }) { Text(stringResource(R.string.mas_agregar), color = BEPrimary) }
            }
            if (cargandoFamilia) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), color = BEPrimary, strokeWidth = 2.dp)
            } else if (familia.isEmpty()) {
                Text(stringResource(R.string.todavia_no_agregaste_familiares), style = MaterialTheme.typography.bodyMedium, color = BETextMuted)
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
            ) { Text(stringResource(R.string.contactar_a_baires_essence), fontWeight = FontWeight.SemiBold) }
            OutlinedButton(
                onClick = { mostrarQueja = true },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = BEPrimary),
                border = androidx.compose.foundation.BorderStroke(1.dp, BEPrimary.copy(0.5f))
            ) { Text(stringResource(R.string.enviar_una_queja_o_reclamo), fontWeight = FontWeight.SemiBold) }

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
            ) { Text(stringResource(R.string.cerrar_sesion), fontWeight = FontWeight.SemiBold) }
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
            titulo = stringResource(R.string.contacto),
            ayuda = stringResource(R.string.escribinos_tu_consulta_te_respondemos_al),
            etiqueta = stringResource(R.string.mensaje),
            onDismiss = { mostrarContacto = false },
            onSend = { mensaje ->
                FirestoreRepository.sendConsulta(fullName.trim(), user?.email ?: "", mensaje)
                mostrarContacto = false
                aviso = texto(R.string.consulta_enviada_te_respondemos_por_email)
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
                aviso = texto(R.string.recibimos_tu_queja_la_va_a)
            }
        )
    }
}

// Mismas claves que la web y que firestore.rules
private val CATEGORIAS_QUEJA = listOf(
    "experiencia" to R.string.experiencia,
    "pago"        to R.string.queja_pago,
    "atencion"    to R.string.queja_atencion,
    "aplicacion"  to R.string.queja_aplicacion,
    "otro"        to R.string.queja_otro
)

@Composable
private fun QuejaDialog(
    experiencias: List<Pair<String, String>>,
    onDismiss: () -> Unit,
    onSend: suspend (categoria: String, servicio: Pair<String, String>?, descripcion: String) -> Unit
) {
    val categorias = CATEGORIAS_QUEJA.map { (clave, nombre) -> clave to stringResource(nombre) }
    val general = "" to stringResource(R.string.queja_general)
    var categoria by remember { mutableStateOf(categorias.first()) }
    var servicio by remember { mutableStateOf(general) }
    MensajeDialog(
        titulo = stringResource(R.string.queja_o_reclamo),
        ayuda = stringResource(R.string.la_recibe_el_equipo_de_baires),
        etiqueta = stringResource(R.string.descripcion),
        onDismiss = onDismiss,
        onSend = { onSend(categoria.first, servicio.takeIf { it != general }, it) }
    ) {
        Desplegable(stringResource(R.string.categoria), categorias, categoria) { categoria = it }
        Desplegable(stringResource(R.string.experiencia_opcional), listOf(general) + experiencias, servicio) { servicio = it }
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
                if (mensaje.isBlank()) { error = texto(R.string.error_escribi_un_mensaje); return@Button }
                enviando = true
                scope.launch {
                    runCatching { onSend(mensaje.trim()) }
                        .onFailure { error = texto(R.string.no_se_pudo_enviar_proba_de); enviando = false }
                }
            }, shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)) {
                Text(if (enviando) stringResource(R.string.enviando) else stringResource(R.string.enviar), color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !enviando) { Text(stringResource(R.string.cancelar), color = BETextSecond) } }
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
        title = { Text(stringResource(R.string.agregar_familiar), fontWeight = FontWeight.Bold, color = BETextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                error?.let { Text(it, color = BEError, style = MaterialTheme.typography.bodySmall) }
                OutlinedTextField(value = nombre, onValueChange = { nombre = it; error = null },
                    label = { Text(stringResource(R.string.nombre_completo)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder))
                OutlinedTextField(value = dni, onValueChange = { dni = it },
                    label = { Text(stringResource(R.string.dni_pasaporte)) }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder))
                OutlinedTextField(value = fechaNacimiento, onValueChange = { fechaNacimiento = it },
                    label = { Text(stringResource(R.string.fecha_nacimiento_dd_mm_yyyy)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder))
                OutlinedTextField(value = relacion, onValueChange = { relacion = it },
                    label = { Text(stringResource(R.string.relacion_conyuge_hijo_a)) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder))
            }
        },
        confirmButton = {
            Button(onClick = {
                if (nombre.isBlank()) { error = texto(R.string.el_nombre_es_obligatorio); return@Button }
                onConfirm(mapOf("nombre" to nombre.trim(), "dni" to dni.trim(), "fechaNacimiento" to fechaNacimiento.trim(), "relacion" to relacion.trim()))
            }, shape = RoundedCornerShape(10.dp), colors = ButtonDefaults.buttonColors(containerColor = BEPrimary)) {
                Text(stringResource(R.string.agregar), color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancelar), color = BETextSecond) } }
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
