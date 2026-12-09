package com.example.vamospues.data.lobbies

import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.estado.EstadoLobby

interface ModeracionComandos {
    suspend fun listarPendientes(usuarioId: String): ApiCallResult<List<DetalleLobbyRemoto>>
    suspend fun revisarLobby(lobbyId: String, usuarioId: String, aprobar: Boolean): ApiCallResult<EstadoLobby>
}
