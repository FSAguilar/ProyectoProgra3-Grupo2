package com.upb.vamospues.ui.screens.perfil

import com.upb.vamospues.model.ResumenLobby
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.enums.EstadoCuenta

sealed interface PerfilUiState {
    data class Contenido(
        val usuario: Usuario,
        val historial: List<ResumenLobby>,
    ) : PerfilUiState {
        val estadoCuenta: EstadoCuenta get() = usuario.estado

        val sinHistorial: Boolean
            get() = estadoCuenta == EstadoCuenta.ACTIVA && historial.isEmpty()
    }

    data object Cargando : PerfilUiState

    data object Error : PerfilUiState
}
