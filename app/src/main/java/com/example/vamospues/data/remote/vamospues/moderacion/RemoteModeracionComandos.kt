package com.example.vamospues.data.remote.vamospues.moderacion

import com.example.vamospues.data.lobbies.ModeracionComandos
import com.example.vamospues.data.mappers.codigoAEstadoLobby
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.DecisionDto
import com.example.vamospues.data.remote.vamospues.common.validarYMapear
import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.estado.EstadoLobby

class RemoteModeracionComandos(
    private val dataSource: ModeracionRemoteDataSource,
) : ModeracionComandos {

    override suspend fun listarPendientes(usuarioId: String): ApiCallResult<List<DetalleLobbyRemoto>> =
        dataSource.listarPendientes(usuarioId).validarYMapear(200, "OK") { lista ->
            lista.map { requireNotNull(it).aDominio() }
        }

    override suspend fun revisarLobby(
        lobbyId: String,
        usuarioId: String,
        aprobar: Boolean,
    ): ApiCallResult<EstadoLobby> =
        dataSource.revisarLobby(lobbyId, usuarioId, DecisionDto(aprobar))
            .validarYMapear(200, "UPDATED") { revisado ->
                require(revisado.id == lobbyId && lobbyId.isNotBlank())
                requireNotNull(revisado.titulo)
                codigoAEstadoLobby(requireNotNull(revisado.estado))
            }
}
