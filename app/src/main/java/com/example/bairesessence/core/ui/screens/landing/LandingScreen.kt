package com.example.bairesessence.core.ui.screens.landing

import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.rememberNavController
import com.example.bairesessence.R
import com.example.bairesessence.core.ui.components.Marca
import com.example.bairesessence.core.ui.components.SelectorIdioma
import com.example.bairesessence.core.navigation.Screen
import com.example.bairesessence.core.ui.theme.*

@Composable
fun LandingScreen(navController: NavHostController) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Background image — FillWidth + TopCenter muestra el Obelisco sin cortarlo
        Image(
            painter = painterResource(id = R.drawable.baires_background),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.FillWidth,
            alignment = Alignment.TopCenter
        )

        // Dark gradient overlay — stronger at bottom
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.35f),
                        Color.Black.copy(alpha = 0.75f)
                    )
                )
            )
        )

        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            SelectorIdioma(Modifier.statusBarsPadding().padding(top = 16.dp))
            Spacer(Modifier.height(28.dp))

            Marca()

            Spacer(Modifier.height(20.dp))

            Text(
                stringResource(R.string.landing_titulo),
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                lineHeight = 40.sp
            )

            Spacer(Modifier.height(12.dp))

            Text(
                stringResource(R.string.tours_gastronomia_cultura_y_experiencias_unicas),
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(0.8f),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.weight(1f))

            Button(
                onClick = { navController.navigate(Screen.Login.route) },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BESol, contentColor = BEDark)
            ) {
                Text(
                    stringResource(R.string.iniciar_sesion),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(12.dp))

            OutlinedButton(
                onClick = { navController.navigate(Screen.Register.route) },
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Color.White.copy(0.7f))
            ) {
                Text(
                    stringResource(R.string.crear_cuenta_gratis),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(48.dp))
        }
    }
}

@Preview
@Composable
fun LandingScreenPreview() {
    BairesEssenceTheme { LandingScreen(navController = rememberNavController()) }
}
