package com.example.bairesessence.core.idioma

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import java.util.Locale

/**
 * Idioma de la app: español (values) e inglés (values-en). Sin elección
 * guardada sigue al teléfono: español si está en español, inglés si no.
 */
object Idioma {
    const val ESPANOL = "es"
    const val INGLES = "en"

    private const val PREFS = "idioma"
    private const val CLAVE = "codigo"

    // Recursos ya traducidos, para textos que se arman fuera de un @Composable
    internal var recursos: Resources? = null
        private set

    /** La web guarda también fr, pt e it: para la app son inglés. */
    fun normalizar(codigo: String?): String =
        if (codigo.orEmpty().lowercase(Locale.ROOT).startsWith(ESPANOL)) ESPANOL else INGLES

    fun actual(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(CLAVE, null)
            ?: normalizar(Resources.getSystem().configuration.locales[0].language)

    /** Después de guardar hay que recrear la Activity para que se aplique. */
    fun guardar(context: Context, codigo: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(CLAVE, normalizar(codigo)).commit()
    }

    /** Contexto con el idioma elegido; se usa en attachBaseContext. */
    fun aplicar(base: Context): Context {
        val config = Configuration(base.resources.configuration)
        config.setLocale(Locale.forLanguageTag(actual(base)))
        return base.createConfigurationContext(config).also { recursos = it.resources }
    }
}

/** Texto traducido fuera de un @Composable (callbacks, ViewModels). */
fun texto(@StringRes id: Int, vararg args: Any): String =
    Idioma.recursos?.getString(id, *args).orEmpty()
