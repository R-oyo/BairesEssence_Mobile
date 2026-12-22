package com.example.bairesessence.core.ui.components

import android.app.Activity
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.bairesessence.R
import com.example.bairesessence.core.idioma.Idioma
import com.example.bairesessence.core.ui.theme.*
import com.example.bairesessence.data.firebase.FirestoreRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Español o inglés, a un toque (RF-02). Con sesión iniciada queda en el perfil;
 * antes de entrar se recuerda y pasa al perfil al iniciar sesión.
 */
@Composable
fun SelectorIdioma(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val actual = stringResource(R.string.codigo_idioma)
    Surface(modifier, shape = RoundedCornerShape(12.dp), color = BESurface, border = androidx.compose.foundation.BorderStroke(1.dp, BEBorder)) {
        Row(Modifier.selectableGroup().padding(4.dp)) {
            listOf(Idioma.ESPANOL to "Español", Idioma.INGLES to "English").forEach { (codigo, nombre) ->
                val elegido = codigo == actual
                Surface(
                    selected = elegido,
                    onClick = {
                        if (!elegido) scope.launch {
                            val uid = FirebaseAuth.getInstance().currentUser?.uid
                            Idioma.guardar(context, codigo, pasarAlPerfil = uid == null)
                            // Sin conexión queda en cola; no se espera para cambiar la pantalla
                            if (uid != null) withTimeoutOrNull(1500) {
                                runCatching { FirestoreRepository.guardarIdioma(uid, codigo) }
                            }
                            (context as? Activity)?.recreate()
                        }
                    },
                    modifier = Modifier.semantics { role = Role.RadioButton },
                    shape = RoundedCornerShape(9.dp),
                    color = if (elegido) BEPrimaryDark else Color.Transparent
                ) {
                    Row(Modifier.heightIn(min = 40.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(nombre, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                            color = if (elegido) Color.White else BETextPrimary)
                    }
                }
            }
        }
    }
}
