package com.upb.vamospues.data.remote.vamospues.moderacion

import com.upb.vamospues.data.lobbies.ModeracionComandos
import com.upb.vamospues.data.mappers.codigoAEstadoLobby
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.validarYMapear
import com.upb.vamospues.model.DetalleLobbyRemoto
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.model.estado.EstadoLobby

class RemoteModeracionComandos(
    private val dataSource: ModeracionRemoteDataSource,
) : ModeracionComandos {

    override suspend fun listarPendientes(usuarioId: String): ApiCallResult<List<DetalleLobbyRemoto>> =
        listarPendientesAutenticado(usuarioId, null)

    suspend fun listarPendientesAutenticado(
        usuarioId: String,
        identidad: UsuarioAutenticado?,
    ): ApiCallResult<List<DetalleLobbyRemoto>> =
        dataSource.listarPendientes(identidad).validarYMapear(200, "OK") { lista ->
            lista.map { requireNotNull(it).aDominio() }
        }

    override suspend fun revisarLobby(
        lobbyId: String,
        usuarioId: String,
        aprobar: Boolean,
    ): ApiCallResult<EstadoLobby> =
        revisarLobbyAutenticado(lobbyId, usuarioId, aprobar, null)

    suspend fun revisarLobbyAutenticado(
        lobbyId: String,
        usuarioId: String,
        aprobar: Boolean,
        identidad: UsuarioAutenticado?,
        motivo: String? = null,
    ): ApiCallResult<EstadoLobby> =
        dataSource.revisarLobby(lobbyId, aprobar, identidad, motivo)
            .validarYMapear(200, "UPDATED") { revisado ->
                require(revisado.id == lobbyId && lobbyId.isNotBlank())
                requireNotNull(revisado.titulo)
                codigoAEstadoLobby(requireNotNull(revisado.estado))
            }
}
