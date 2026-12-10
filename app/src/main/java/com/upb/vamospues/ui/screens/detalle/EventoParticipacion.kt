package com.upb.vamospues.ui.screens.detalle

import com.upb.vamospues.model.enums.EstadoParticipacion

sealed interface EventoParticipacion {
    data class Actualizada(val lobbyId: String, val estado: EstadoParticipacion) : EventoParticipacion
    data class Fallida(val lobbyId: String, val mensaje: String) : EventoParticipacion
}
