package com.upb.vamospues.data.lobbies

import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult

interface LobbyComandos {
    suspend fun crearLobby(organizadorId: String, solicitud: SolicitudCrearLobby): ApiCallResult<String>
    suspend fun actualizarLobby(
        lobbyId: String,
        usuarioId: String,
        solicitud: SolicitudCrearLobby,
    ): ApiCallResult<Unit>

    suspend fun eliminarLobby(lobbyId: String, usuarioId: String): ApiCallResult<Unit>
}
