package com.upb.vamospues.ui.screens.auth

import com.upb.vamospues.data.auth.EstadoSesion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class AuthFormularioUiState(
    val email: String = "",
    val nombre: String = "",
    val enviando: Boolean = false,
    val error: String? = null,
    val aviso: String? = null,
)

sealed interface EventoAuth {
    data object RecuperacionSolicitada : EventoAuth
}

interface AuthViewModelContract {
    val formulario: StateFlow<AuthFormularioUiState>
    val sesion: StateFlow<EstadoSesion>
    val eventos: Flow<EventoAuth>

    fun cambiarEmail(email: String)
    fun cambiarNombre(nombre: String)
    fun iniciarSesion(contrasena: String)
    fun registrar(contrasena: String)
    fun recuperarContrasena()
    fun completarPerfil()
    fun reintentar()
    fun reenviarVerificacion() {}
    fun cerrarSesion()
}
