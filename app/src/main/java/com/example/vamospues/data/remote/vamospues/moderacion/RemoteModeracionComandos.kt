package com.example.vamospues.data.remote.vamospues.moderacion

import com.example.vamospues.data.lobbies.ModeracionComandos
import com.example.vamospues.data.mappers.codigoAEstadoLobby
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.ApiData
import com.example.vamospues.data.remote.vamospues.common.DecisionDto
import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.estado.EstadoLobby

class RemoteModeracionComandos(
    private val dataSource: ModeracionRemoteDataSource,
) : ModeracionComandos {

    override suspend fun listarPendientes(usuarioId: String): ApiCallResult<List<DetalleLobbyRemoto>> {
        return when (val result = dataSource.listarPendientes(usuarioId)) {
            is ApiCallResult.Success -> {
                val listaDom = result.data.payload.orEmpty().map { it.aDominio() }
                ApiCallResult.Success(
                    httpStatus = result.httpStatus,
                    data = ApiData(
                        success = true,
                        code = result.data.code,
                        message = result.data.message,
                        payload = listaDom,
                    ),
                    metadata = result.metadata,
                )
            }
            is ApiCallResult.Failure -> result
        }
    }

    override suspend fun revisarLobby(
        lobbyId: String,
        usuarioId: String,
        aprobar: Boolean,
    ): ApiCallResult<EstadoLobby> {
        val decision = DecisionDto(aprobar = aprobar)
        return when (val result = dataSource.revisarLobby(lobbyId, usuarioId, decision)) {
            is ApiCallResult.Success -> {
                val estadoCodigo = requireNotNull(result.data.payload?.estado) {
                    "El servidor no devolvió el estado del lobby revisado."
                }
                val estadoDom = codigoAEstadoLobby(estadoCodigo)
                ApiCallResult.Success(
                    httpStatus = result.httpStatus,
                    data = ApiData(
                        success = true,
                        code = result.data.code,
                        message = result.data.message,
                        payload = estadoDom,
                    ),
                    metadata = result.metadata,
                )
            }
            is ApiCallResult.Failure -> result
        }
    }
}
