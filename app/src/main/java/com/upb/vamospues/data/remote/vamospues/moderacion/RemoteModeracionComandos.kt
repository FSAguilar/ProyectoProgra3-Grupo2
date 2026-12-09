package com.upb.vamospues.data.remote.vamospues.moderacion

import com.upb.vamospues.data.lobbies.ModeracionComandos
import com.upb.vamospues.data.mappers.codigoAEstadoLobby
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.DecisionDto
import com.upb.vamospues.data.remote.vamospues.common.validarYMapear
import com.upb.vamospues.model.DetalleLobbyRemoto
import com.upb.vamospues.model.estado.EstadoLobby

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
