package com.example.bairesessence.core.ui.screens.login

import androidx.compose.ui.res.stringResource
import com.example.bairesessence.core.idioma.texto
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.navigation.NavHostController
import com.example.bairesessence.R
import com.example.bairesessence.core.navigation.Screen
import com.example.bairesessence.core.ui.theme.*
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun BairesEssenceLogin(navController: NavHostController) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var resetMessage by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    val isPreview = LocalInspectionMode.current
    val context = LocalContext.current
    val auth: FirebaseAuth? = if (!isPreview) FirebaseAuth.getInstance() else null
    val scope = rememberCoroutineScope()

    fun handleGoogleSignIn() {
        errorMessage = null
        isLoading = true
        scope.launch {
            try {
                val credentialManager = CredentialManager.create(context)
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(context.getString(R.string.default_web_client_id))
                    .setAutoSelectEnabled(false)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val result = credentialManager.getCredential(context = context, request = request)
                val googleCredential = GoogleIdTokenCredential.createFrom(result.credential.data)
                val firebaseCredential = GoogleAuthProvider.getCredential(googleCredential.idToken, null)

                val authResult = auth!!.signInWithCredential(firebaseCredential).await()
                val uid = authResult.user?.uid ?: throw Exception("UID nulo.")
                val firebaseUser = authResult.user
                val ref = FirebaseFirestore.getInstance().collection("users").document(uid)
                val doc = ref.get().await()

                if (!doc.exists()) {
                    ref.set(mapOf(
                        "userId"   to uid,
                        "email"    to (firebaseUser?.email ?: ""),
                        "fullname" to (firebaseUser?.displayName ?: ""),
                        "role"     to "user",
                        "activo"   to true
                    )).await()
                } else {
                    val activo = doc.getBoolean("activo") ?: true
                    if (!activo) {
                        auth.signOut()
                        errorMessage = texto(R.string.tu_cuenta_esta_desactivada)
                        isLoading = false
                        return@launch
                    }
                }
                isLoading = false
                navController.navigate(Screen.Home.route) {
                    popUpTo(Screen.Landing.route) { inclusive = true }
                }
            } catch (e: GetCredentialCancellationException) {
                isLoading = false
                // usuario canceló — sin mensaje de error
            } catch (e: GetCredentialException) {
                isLoading = false
                Log.e("GoogleSignIn", "GetCredentialException", e)
                errorMessage = texto(R.string.google_sign_in_no_disponible_verifica)
            } catch (e: Exception) {
                isLoading = false
                Log.e("GoogleSignIn", "Exception durante sign-in", e)
                errorMessage = e.message ?: texto(R.string.error_en_la_autenticacion)
            }
        }
    }

    LoginScreenUI(
        email = email,
        onEmailChange = { email = it; errorMessage = null },
        password = password,
        onPasswordChange = { password = it; errorMessage = null },
        onLoginClick = {
            if (email.isBlank() || password.isBlank()) {
                errorMessage = texto(R.string.completa_email_y_contrasena)
                return@LoginScreenUI
            }
            isLoading = true
            auth?.signInWithEmailAndPassword(email, password)
                ?.addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        val uid = task.result?.user?.uid ?: return@addOnCompleteListener
                        FirebaseFirestore.getInstance().collection("users").document(uid).get()
                            .addOnSuccessListener { doc ->
                                val activo = doc.getBoolean("activo") ?: true
                                isLoading = false
                                if (!activo) {
                                    auth.signOut()
                                    errorMessage = texto(R.string.tu_cuenta_esta_desactivada)
                                } else {
                                    navController.navigate(Screen.Home.route) { popUpTo(Screen.Landing.route) { inclusive = true } }
                                }
                            }
                            .addOnFailureListener {
                                isLoading = false
                                navController.navigate(Screen.Home.route) { popUpTo(Screen.Landing.route) { inclusive = true } }
                            }
                    } else {
                        isLoading = false
                        errorMessage = task.exception?.message ?: texto(R.string.email_o_contrasena_incorrectos)
                    }
                }
        },
        onGoogleLoginClick = { handleGoogleSignIn() },
        onRegisterClick = { navController.navigate(Screen.Register.route) },
        onForgotPasswordClick = {
            if (email.isBlank()) { errorMessage = texto(R.string.ingresa_tu_email_para_recuperar_la); return@LoginScreenUI }
            errorMessage = null; resetMessage = null
            FirebaseAuth.getInstance().sendPasswordResetEmail(email.trim())
                .addOnSuccessListener { resetMessage = texto(R.string.te_enviamos_un_mail_para_restablecer) }
                .addOnFailureListener { resetMessage = null; errorMessage = it.localizedMessage ?: texto(R.string.no_se_pudo_enviar_el_mail) }
        },
        errorMessage = errorMessage,
        resetMessage = resetMessage,
        isLoading = isLoading
    )
}

@Composable
fun LoginScreenUI(
    email: String,
    onEmailChange: (String) -> Unit,
    password: String,
    onPasswordChange: (String) -> Unit,
    onLoginClick: () -> Unit,
    onGoogleLoginClick: () -> Unit,
    onRegisterClick: () -> Unit,
    onForgotPasswordClick: () -> Unit = {},
    errorMessage: String?,
    resetMessage: String? = null,
    isLoading: Boolean
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Background image
        Image(
            painter = painterResource(id = R.drawable.baires_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        // Gradient overlay
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Black.copy(0.4f), Color.Black.copy(0.85f)))
            )
        )

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(80.dp))

            // Brand
            Surface(shape = RoundedCornerShape(8.dp), color = BEPrimary) {
                Text(
                    "BAIRES ESSENCE",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White, fontWeight = FontWeight.Bold, letterSpacing = 2.sp
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.bienvenido_de_vuelta), style = MaterialTheme.typography.headlineSmall,
                color = Color.White, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.inicia_sesion_para_continuar), style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(0.7f))

            Spacer(Modifier.weight(1f))

            // Form card
            Surface(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                color = BESurface
            ) {
                Column(modifier = Modifier.padding(24.dp)) {
                    if (isLoading) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = BEPrimary,
                            trackColor = BEBorder
                        )
                        Spacer(Modifier.height(16.dp))
                    }

                    errorMessage?.let {
                        Surface(shape = RoundedCornerShape(8.dp), color = BEError.copy(0.1f)) {
                            Text(it, modifier = Modifier.fillMaxWidth().padding(10.dp),
                                color = BEError, style = MaterialTheme.typography.bodySmall)
                        }
                        Spacer(Modifier.height(12.dp))
                    }

                    OutlinedTextField(
                        value = email, onValueChange = onEmailChange,
                        label = { Text(stringResource(R.string.email)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder
                        ),
                        enabled = !isLoading
                    )

                    Spacer(Modifier.height(12.dp))

                    OutlinedTextField(
                        value = password, onValueChange = onPasswordChange,
                        label = { Text(stringResource(R.string.contrasena)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = BEPrimary, unfocusedBorderColor = BEBorder
                        ),
                        enabled = !isLoading
                    )

                    if (resetMessage != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(resetMessage, color = BEPrimary, fontSize = 12.sp)
                    }

                    Spacer(Modifier.height(4.dp))

                    TextButton(
                        onClick = onForgotPasswordClick,
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text(stringResource(R.string.olvidaste_tu_contrasena), color = BETextSecond, fontSize = 13.sp)
                    }

                    Spacer(Modifier.height(8.dp))

                    Button(
                        onClick = onLoginClick,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BEPrimary),
                        enabled = !isLoading
                    ) {
                        Text(stringResource(R.string.iniciar_sesion), fontWeight = FontWeight.Bold, color = Color.White, fontSize = 16.sp)
                    }

                    Spacer(Modifier.height(12.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f), color = BEBorder)
                        Text("  o  ", color = BETextMuted, style = MaterialTheme.typography.bodySmall)
                        HorizontalDivider(modifier = Modifier.weight(1f), color = BEBorder)
                    }

                    Spacer(Modifier.height(12.dp))

                    OutlinedButton(
                        onClick = onGoogleLoginClick,
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BETextPrimary),
                        border = androidx.compose.foundation.BorderStroke(1.dp, BEBorder),
                        enabled = !isLoading
                    ) {
                        Text(stringResource(R.string.continuar_con_google), fontWeight = FontWeight.SemiBold)
                    }

                    Spacer(Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(stringResource(R.string.no_tenes_cuenta), color = BETextSecond, fontSize = 14.sp)
                        TextButton(onClick = onRegisterClick, enabled = !isLoading) {
                            Text(stringResource(R.string.registrate), color = BEPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }
}

@Preview(showBackground = true)
@Composable
fun BairesEssenceLoginPreview() {
    BairesEssenceTheme {
        LoginScreenUI(
            email = "", onEmailChange = {}, password = "", onPasswordChange = {},
            onLoginClick = {}, onGoogleLoginClick = {}, onRegisterClick = {},
            errorMessage = null, isLoading = false
        )
    }
}
