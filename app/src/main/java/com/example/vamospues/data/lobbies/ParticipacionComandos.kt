package com.example.vamospues.data.lobbies

import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.model.ParticipanteVisible

interface ParticipacionComandos {
    suspend fun listarParticipaciones(lobbyId: String, usuarioId: String): ApiCallResult<List<ParticipanteVisible>>
    suspend fun participar(
        lobbyId: String,
        usuarioId: String,
        codigoInvitacion: String? = null,
    ): ApiCallResult<ParticipanteVisible>

    suspend fun cancelarParticipacion(lobbyId: String, usuarioId: String): ApiCallResult<ParticipanteVisible>
    suspend fun resolverSolicitud(
        lobbyId: String,
        usuarioId: String,
        participanteId: String,
        aprobar: Boolean,
    ): ApiCallResult<ParticipanteVisible>

    suspend fun eliminarParticipacion(lobbyId: String, usuarioId: String): ApiCallResult<ParticipanteVisible>
}
