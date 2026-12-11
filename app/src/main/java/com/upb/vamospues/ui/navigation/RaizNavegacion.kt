package com.upb.vamospues.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.upb.vamospues.data.auth.EstadoSesion
import com.upb.vamospues.ui.components.AuroraBackground
import com.upb.vamospues.ui.components.PantallaCargando
import com.upb.vamospues.ui.screens.auth.AuthViewModelContract
import com.upb.vamospues.ui.screens.auth.CompletarPerfilScreen
import com.upb.vamospues.ui.screens.auth.CuentaRestringidaScreen
import com.upb.vamospues.ui.screens.auth.ErrorSesionScreen
import com.upb.vamospues.ui.screens.auth.VerificacionCorreoScreen

/**
 * Clave del alcance protegido: solo existe con una sesión [EstadoSesion.Activa]. Cualquier otro
 * estado (incluido `Cargando`) desmonta el grafo protegido y libera sus ViewModels.
 */
internal fun claveAlcanceSesion(estado: EstadoSesion): String? =
    (estado as? EstadoSesion.Activa)?.usuario?.id

/**
 * Raíz de la app. Decide qué se muestra a partir de la sesión y nunca al revés: las pantallas no
 * navegan por su cuenta al entrar o salir.
 *
 * - Cargando → indicador · SinSesion → [AuthGraph] · RequierePerfil → completar perfil
 * - Activa → [NavGraph] existente · Restringida → aviso y salir · Error → reintentar o salir
 *
 * El [NavGraph] solo se compone con una sesión activa, así que ninguna ruta protegida (ni una ruta
 * directa) es alcanzable sin ella. Al cerrar sesión o cambiar de UID se desmonta: su back stack, su
 * estado guardado y sus ViewModels se descartan y la siguiente cuenta empieza desde cero.
 */
@Composable
fun AppRaiz(auth: AuthViewModelContract) {
    val sesion by auth.sesion.collectAsStateWithLifecycle()
    val formulario by auth.formulario.collectAsStateWithLifecycle()
    val almacenes: AlmacenesDeSesion = viewModel()
    val clave = claveAlcanceSesion(sesion)

    LaunchedEffect(clave) {
        if (clave == null) almacenes.liberar()
    }

    when (val estado = sesion) {
        is EstadoSesion.Activa -> AlcanceDeSesion(almacenes, estado.usuario.id) {
            NavGraph(usuarioSesion = estado.usuario, onCerrarSesion = auth::cerrarSesion)
        }
        else -> AuroraBackground(Modifier.fillMaxSize()) {
            when (estado) {
                EstadoSesion.Cargando -> PantallaCargando(mensaje = "Verificando tu sesión…")
                EstadoSesion.SinSesion -> AuthGraph(auth)
                is EstadoSesion.VerificacionPendiente -> VerificacionCorreoScreen(
                    email = estado.identidad.email,
                    state = formulario,
                    onComprobar = auth::reintentar,
                    onReenviar = auth::reenviarVerificacion,
                    onCerrarSesion = auth::cerrarSesion,
                )
                is EstadoSesion.RequierePerfil -> CompletarPerfilScreen(
                    state = formulario,
                    email = estado.identidad.email,
                    onNombreChange = auth::cambiarNombre,
                    onContinuar = auth::completarPerfil,
                    onCerrarSesion = auth::cerrarSesion,
                )
                is EstadoSesion.Restringida -> CuentaRestringidaScreen(
                    estado = estado.estado,
                    onCerrarSesion = auth::cerrarSesion,
                )
                is EstadoSesion.Error -> ErrorSesionScreen(
                    mensaje = estado.mensaje,
                    reintentando = formulario.enviando,
                    onReintentar = auth::reintentar,
                    onCerrarSesion = auth::cerrarSesion,
                )
                is EstadoSesion.Activa -> Unit
            }
        }
    }
}

/**
 * Da al grafo protegido un [ViewModelStore] propio de la sesión. Sobrevive a rotaciones (vive en un
 * ViewModel de la Activity) y se limpia al cambiar de UID o al salir, de modo que ningún ViewModel
 * de pantalla (historial, revisión, comandos en curso) pasa de una cuenta a otra.
 */
@Composable
private fun AlcanceDeSesion(almacenes: AlmacenesDeSesion, clave: String, contenido: @Composable () -> Unit) {
    key(clave) {
        val dueno = remember(almacenes) {
            val store = almacenes.para(clave)
            object : ViewModelStoreOwner {
                override val viewModelStore: ViewModelStore = store
            }
        }
        CompositionLocalProvider(LocalViewModelStoreOwner provides dueno) { contenido() }
    }
}

internal class AlmacenesDeSesion : ViewModel() {
    private var clave: String? = null
    private var store: ViewModelStore? = null

    fun para(nuevaClave: String): ViewModelStore {
        val actual = store
        if (actual != null && clave == nuevaClave) return actual
        liberar()
        return ViewModelStore().also {
            store = it
            clave = nuevaClave
        }
    }

    fun liberar() {
        store?.clear()
        store = null
        clave = null
    }

    override fun onCleared() = liberar()
}
