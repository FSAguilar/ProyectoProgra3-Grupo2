package com.upb.vamospues.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.upb.vamospues.ui.screens.auth.AuthFormularioUiState
import com.upb.vamospues.ui.screens.auth.AuthViewModelContract
import com.upb.vamospues.ui.screens.auth.EventoAuth
import com.upb.vamospues.ui.screens.auth.LoginScreen
import com.upb.vamospues.ui.screens.auth.RecuperarContrasenaScreen
import com.upb.vamospues.ui.screens.auth.RegistroScreen

internal object RutasAuth {
    const val LOGIN = "auth/login"
    const val REGISTRO = "auth/registro"
    const val RECUPERAR = "auth/recuperar"
}

/**
 * El formulario es compartido por las tres pantallas (el correo escrito se conserva al cambiar de
 * una a otra), pero un error solo se muestra en la pantalla que hizo el envío que lo produjo.
 */
internal fun AuthFormularioUiState.paraRuta(ruta: String?, origenEnvio: String?): AuthFormularioUiState =
    if (error != null && ruta != origenEnvio) copy(error = null) else this

/**
 * Flujo sin sesión: login, registro y recuperación. Recibe el único [AuthViewModelContract] de la
 * app; ninguna pantalla crea el suyo. No navega al entrar: la raíz reacciona al cambio de sesión.
 */
@Composable
fun AuthGraph(auth: AuthViewModelContract, modifier: Modifier = Modifier) {
    val navController = rememberNavController()
    val formulario by auth.formulario.collectAsStateWithLifecycle()
    val entrada by navController.currentBackStackEntryAsState()
    val rutaActual = entrada?.destination?.route
    var origenEnvio by rememberSaveable { mutableStateOf<String?>(null) }
    var recuperacionEnviada by rememberSaveable { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(auth, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            auth.eventos.collect { evento ->
                when (evento) {
                    EventoAuth.RecuperacionSolicitada -> recuperacionEnviada = true
                }
            }
        }
    }

    fun enviarDesde(ruta: String, accion: () -> Unit) {
        if (formulario.enviando) return
        origenEnvio = ruta
        accion()
    }

    NavHost(navController = navController, startDestination = RutasAuth.LOGIN, modifier = modifier) {
        composable(RutasAuth.LOGIN) {
            // Contraseña efímera: `remember` (no `rememberSaveable`) para que nunca llegue al Bundle.
            var contrasena by remember { mutableStateOf("") }
            LoginScreen(
                state = formulario.paraRuta(rutaActual, origenEnvio),
                contrasena = contrasena,
                onEmailChange = auth::cambiarEmail,
                onContrasenaChange = { contrasena = it },
                onEntrar = { enviarDesde(RutasAuth.LOGIN) { auth.iniciarSesion(contrasena) } },
                onCrearCuenta = { navController.irA(RutasAuth.REGISTRO) },
                onOlvideContrasena = {
                    recuperacionEnviada = false
                    navController.irA(RutasAuth.RECUPERAR)
                },
            )
        }
        composable(RutasAuth.REGISTRO) {
            var contrasena by remember { mutableStateOf("") }
            var confirmacion by remember { mutableStateOf("") }
            var errorConfirmacion by remember { mutableStateOf(false) }
            RegistroScreen(
                state = formulario.paraRuta(rutaActual, origenEnvio),
                contrasena = contrasena,
                confirmacion = confirmacion,
                errorConfirmacion = errorConfirmacion,
                onNombreChange = auth::cambiarNombre,
                onEmailChange = auth::cambiarEmail,
                onContrasenaChange = {
                    contrasena = it
                    errorConfirmacion = false
                },
                onConfirmacionChange = {
                    confirmacion = it
                    errorConfirmacion = false
                },
                onCrearCuenta = {
                    if (contrasena != confirmacion) {
                        errorConfirmacion = true
                    } else {
                        enviarDesde(RutasAuth.REGISTRO) { auth.registrar(contrasena) }
                    }
                },
                onYaTengoCuenta = { navController.volverAlLogin() },
            )
        }
        composable(RutasAuth.RECUPERAR) {
            RecuperarContrasenaScreen(
                state = formulario.paraRuta(rutaActual, origenEnvio),
                enviada = recuperacionEnviada,
                onEmailChange = {
                    recuperacionEnviada = false
                    auth.cambiarEmail(it)
                },
                onEnviar = { enviarDesde(RutasAuth.RECUPERAR) { auth.recuperarContrasena() } },
                onVolverAlLogin = { navController.volverAlLogin() },
            )
        }
    }
}

private fun NavHostController.irA(ruta: String) = navigate(ruta) { launchSingleTop = true }

private fun NavHostController.volverAlLogin() {
    if (!popBackStack(RutasAuth.LOGIN, inclusive = false)) {
        navigate(RutasAuth.LOGIN) { launchSingleTop = true }
    }
}
