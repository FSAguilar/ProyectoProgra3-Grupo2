package com.upb.vamospues

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.viewmodel.compose.viewModel
import com.upb.vamospues.ui.navigation.AppRaiz
import com.upb.vamospues.ui.screens.auth.AuthViewModel
import com.upb.vamospues.ui.screens.auth.AuthViewModelDemo
import com.upb.vamospues.ui.theme.MyApplicationTheme

/** Tiempo mínimo que se muestra el logo al abrir la app (la demo carga al instante). */
private const val DuracionSplashMs = 700L
private const val DuracionSalidaSplashMs = 250L

class MainActivity : ComponentActivity() {
    override fun onStart() {
        super.onStart()
        if (!Config.MODO_DEMO) com.upb.vamospues.data.VamosPuesDependencias.obtener(applicationContext).actualizarSesion()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            val fin = SystemClock.uptimeMillis() + DuracionSplashMs
            splash.setKeepOnScreenCondition { SystemClock.uptimeMillis() < fin }
        }
        splash.setOnExitAnimationListener { vista ->
            vista.view.animate()
                .alpha(0f)
                .setDuration(DuracionSalidaSplashMs)
                .withEndAction { vista.remove() }
                .start()
        }
        enableEdgeToEdge()
        val dependencias = com.upb.vamospues.data.VamosPuesDependencias.obtener(applicationContext)
        setContent {
            MyApplicationTheme {
                if (Config.MODO_DEMO) {
                    // Demo sin red: sesión simulada en memoria para recorrer login, registro y salida.
                    AppRaiz(auth = viewModel<AuthViewModelDemo>())
                } else {
                    AppRaiz(auth = viewModel<AuthViewModel>(factory = dependencias.authViewModelFactory))
                }
            }
        }
    }
}

