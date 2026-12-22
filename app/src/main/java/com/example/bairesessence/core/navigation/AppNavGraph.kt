package com.example.bairesessence.core.navigation

import com.example.bairesessence.data.firebase.FirestoreRepository
import com.example.bairesessence.core.idioma.Idioma
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.bairesessence.core.ui.screens.carrito.CarritoViewModel
import com.example.bairesessence.core.ui.screens.detalle.DetalleScreen
import com.example.bairesessence.core.ui.screens.favoritos.FavoritosScreen
import com.example.bairesessence.core.ui.screens.home.MainScreen
import com.example.bairesessence.core.ui.screens.itinerary.ItineraryScreen
import com.example.bairesessence.core.ui.screens.landing.LandingScreen
import com.example.bairesessence.core.ui.screens.login.BairesEssenceLogin
import com.example.bairesessence.core.ui.screens.mapa.MapaScreen
import com.example.bairesessence.core.ui.screens.pagos.PagoDetalleScreen
import com.example.bairesessence.core.ui.screens.paquetes.PaqueteDetalleScreen
import com.example.bairesessence.core.ui.screens.paquetes.PaquetesScreen
import com.example.bairesessence.core.ui.screens.perfil.PerfilScreen
import com.example.bairesessence.core.ui.screens.register.BairesEssenceRegister
import com.example.bairesessence.core.ui.screens.chat.ChatScreen
import com.example.bairesessence.core.ui.screens.reservas.MisReservasScreen
import com.example.bairesessence.core.ui.screens.reservas.ReservaDetalleScreen
import com.example.bairesessence.core.ui.screens.reservas.ReservaExitosaScreen
import com.example.bairesessence.core.ui.screens.splash.SplashScreen
import com.google.firebase.auth.FirebaseAuth

sealed class Screen(val route: String) {
    object Splash         : Screen("splash")
    object Landing        : Screen("landing")
    object Login          : Screen("login")
    object Register       : Screen("register")
    object Home           : Screen("home")
    object Favoritos      : Screen("favoritos")
    object Perfil         : Screen("perfil")
    object MisReservas    : Screen("mis_reservas")
    object ReservaDetalle : Screen("reserva/{reservaId}")
    object ReservaExitosa : Screen("reserva_exitosa")
    object Detalle        : Screen("detalle/{servicioId}")
    object Itinerary      : Screen("itinerary")
    object PagoDetalle    : Screen("pago_detalle/{reservaId}")
    object Chat           : Screen("chat/{reservaId}")
    object Mapa           : Screen("mapa")
    object MapaFiltrado   : Screen("mapa_filtrado/{filter}")
    object Paquetes       : Screen("paquetes")
    object PaqueteDetalle : Screen("paquete_detalle/{paqueteId}")
}

private val AUTH_ROUTES = setOf(Screen.Landing.route, Screen.Login.route, Screen.Register.route)
private val PROTECTED_ROUTES = setOf(
    Screen.Home.route, Screen.Favoritos.route, Screen.Perfil.route,
    Screen.MisReservas.route, Screen.ReservaDetalle.route, Screen.ReservaExitosa.route,
    Screen.Itinerary.route, "pago_detalle/{reservaId}",
    "chat/{reservaId}", "mapa", "mapa_filtrado/{filter}",
    "paquetes", "paquete_detalle/{paqueteId}"
)

@Composable
fun AppNavGraph(navController: NavHostController = rememberNavController()) {
    val carritoVm: CarritoViewModel = viewModel()

    val auth = FirebaseAuth.getInstance()

    val context = LocalContext.current
    var uid by remember { mutableStateOf(auth.currentUser?.uid) }

    // Al iniciar sesión se aplica el idioma preferido del perfil (RF-02), salvo que
    // haya elegido uno en la pantalla de ingreso: ese pasa al perfil
    LaunchedEffect(uid) {
        val id = uid ?: return@LaunchedEffect
        if (Idioma.faltaPasarAlPerfil(context)) {
            val elegido = Idioma.actual(context)
            runCatching { FirestoreRepository.pasarIdiomaAlPerfil(id, elegido) }
                .onSuccess { Idioma.guardar(context, elegido) }
            return@LaunchedEffect
        }
        val preferido = runCatching { FirestoreRepository.fetchIdioma(id) }.getOrNull()
            ?: return@LaunchedEffect
        if (Idioma.normalizar(preferido) != Idioma.actual(context)) {
            Idioma.guardar(context, preferido)
            (context as? Activity)?.recreate()
        }
    }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            uid = firebaseAuth.currentUser?.uid
            if (firebaseAuth.currentUser == null &&
                navController.currentDestination?.route in PROTECTED_ROUTES
            ) {
                navController.navigate(Screen.Landing.route) { popUpTo(0) { inclusive = true } }
            }
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    NavHost(navController = navController, startDestination = Screen.Splash.route) {

        // ── Splash
        composable(Screen.Splash.route) { SplashScreen(navController) }

        // ── Auth
        composable(Screen.Landing.route)  { LandingScreen(navController) }
        composable(Screen.Login.route)    { BairesEssenceLogin(navController) }
        composable(Screen.Register.route) { BairesEssenceRegister(navController) }

        // ── App principal
        composable(Screen.Home.route) {
            MainScreen(navController = navController, carritoVm = carritoVm)
        }
        composable(Screen.Favoritos.route)   { FavoritosScreen(navController) }
        composable(Screen.Perfil.route)      { PerfilScreen(navController) }
        composable(Screen.MisReservas.route) { MisReservasScreen(navController) }
        composable(Screen.ReservaExitosa.route) { ReservaExitosaScreen(navController, carritoVm.ultimaReserva) }
        composable(Screen.Itinerary.route) { ItineraryScreen(navController) }

        // ── Detalle de una reserva
        composable(
            route = Screen.ReservaDetalle.route,
            arguments = listOf(navArgument("reservaId") { type = NavType.StringType })
        ) { back ->
            val id = back.arguments?.getString("reservaId") ?: return@composable
            ReservaDetalleScreen(navController = navController, reservaId = id)
        }

        // ── Pago de una reserva (MercadoPago)
        composable(
            route = Screen.PagoDetalle.route,
            arguments = listOf(navArgument("reservaId") { type = NavType.StringType })
        ) { back ->
            val id = back.arguments?.getString("reservaId") ?: return@composable
            PagoDetalleScreen(navController = navController, reservaId = id)
        }

        // ── Chat de reserva
        composable(
            route = Screen.Chat.route,
            arguments = listOf(navArgument("reservaId") { type = NavType.StringType })
        ) { back ->
            val id = back.arguments?.getString("reservaId") ?: return@composable
            ChatScreen(navController = navController, reservaId = id)
        }

        // ── Detalle de servicio (con carrito compartido)
        composable(
            route = Screen.Detalle.route,
            arguments = listOf(navArgument("servicioId") { type = NavType.StringType })
        ) { back ->
            val id = back.arguments?.getString("servicioId") ?: return@composable
            DetalleScreen(navController = navController, servicioId = id, carritoVm = carritoVm)
        }

        // ── Mapa de actividades
        composable(Screen.Mapa.route) { MapaScreen(navController) }
        composable(
            route = Screen.MapaFiltrado.route,
            arguments = listOf(navArgument("filter") { type = NavType.StringType })
        ) { back ->
            MapaScreen(navController, filter = back.arguments?.getString("filter") ?: "all")
        }

        // ── Paquetes por agencia
        composable(Screen.Paquetes.route) { PaquetesScreen(navController) }
        composable(
            route = Screen.PaqueteDetalle.route,
            arguments = listOf(navArgument("paqueteId") { type = NavType.StringType })
        ) { back ->
            val id = back.arguments?.getString("paqueteId") ?: return@composable
            PaqueteDetalleScreen(navController = navController, paqueteId = id, carritoVm = carritoVm)
        }
    }
}
