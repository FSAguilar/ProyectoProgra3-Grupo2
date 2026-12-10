package com.upb.vamospues.data.lobbies

import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.model.DetalleLobbyRemoto
import com.upb.vamospues.model.estado.EstadoLobby

interface ModeracionComandos {
    suspend fun listarPendientes(usuarioId: String): ApiCallResult<List<DetalleLobbyRemoto>>
    suspend fun revisarLobby(lobbyId: String, usuarioId: String, aprobar: Boolean): ApiCallResult<EstadoLobby>
}
