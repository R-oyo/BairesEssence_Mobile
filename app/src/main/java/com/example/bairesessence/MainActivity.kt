// MainActivity.kt
package com.example.bairesessence

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import coil.Coil
import coil.ImageLoader
import com.example.bairesessence.core.idioma.Idioma
import com.example.bairesessence.core.navigation.AppNavGraph
import com.example.bairesessence.core.ui.theme.BairesEssenceTheme
import com.google.firebase.FirebaseApp
import okhttp3.OkHttpClient

// Wikimedia Commons (origen de las fotos de los servicios) rechaza con 403 el
// User-Agent genérico de OkHttp: su política pide identificar la app y un contacto.
private const val USER_AGENT_IMAGENES =
    "BairesEssence/${BuildConfig.VERSION_NAME} (Android; https://github.com/R-oyo/BairesEssence_Mobile)"

class MainActivity : ComponentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Idioma.aplicar(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this) // Inicializa Firebase

        Coil.setImageLoader {
            ImageLoader.Builder(applicationContext)
                .okHttpClient {
                    OkHttpClient.Builder()
                        .addInterceptor { chain ->
                            chain.proceed(
                                chain.request().newBuilder()
                                    .header("User-Agent", USER_AGENT_IMAGENES)
                                    .build()
                            )
                        }
                        .build()
                }
                .build()
        }

        setContent {
            BairesEssenceTheme {
                AppNavGraph()
            }
        }
    }
}
