package com.example.vamospues.data.remote.vamospues.lobbies.write

import com.example.vamospues.data.lobbies.LobbyComandos
import com.example.vamospues.data.lobbies.SolicitudCrearLobby
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.ApiData

class RemoteLobbyComandos(
    private val dataSource: LobbiesWriteRemoteDataSource,
) : LobbyComandos {

    override suspend fun crearLobby(
        organizadorId: String,
        solicitud: SolicitudCrearLobby,
    ): ApiCallResult<String> {
        val dto = solicitud.aCrearDto(organizadorId)
        return when (val result = dataSource.crearLobby(dto)) {
            is ApiCallResult.Success -> {
                val serverId = requireNotNull(result.data.payload?.id) {
                    "El servidor no devolvió el ID del lobby creado."
                }
                ApiCallResult.Success(
                    httpStatus = result.httpStatus,
                    data = ApiData(
                        success = true,
                        code = result.data.code,
                        message = result.data.message,
                        payload = serverId,
                    ),
                    metadata = result.metadata,
                )
            }
            is ApiCallResult.Failure -> result
        }
    }

    override suspend fun actualizarLobby(
        lobbyId: String,
        usuarioId: String,
        solicitud: SolicitudCrearLobby,
    ): ApiCallResult<Unit> {
        val dto = solicitud.aActualizarDto()
        return when (val result = dataSource.actualizarLobby(lobbyId, usuarioId, dto)) {
            is ApiCallResult.Success -> {
                ApiCallResult.Success(
                    httpStatus = result.httpStatus,
                    data = ApiData(
                        success = true,
                        code = result.data.code,
                        message = result.data.message,
                        payload = Unit,
                    ),
                    metadata = result.metadata,
                )
            }
            is ApiCallResult.Failure -> result
        }
    }

    override suspend fun eliminarLobby(
        lobbyId: String,
        usuarioId: String,
    ): ApiCallResult<Unit> {
        return when (val result = dataSource.eliminarLobby(lobbyId, usuarioId)) {
            is ApiCallResult.Success -> {
                ApiCallResult.Success(
                    httpStatus = result.httpStatus,
                    data = ApiData(
                        success = true,
                        code = result.data.code,
                        message = result.data.message,
                        payload = Unit,
                    ),
                    metadata = result.metadata,
                )
            }
            is ApiCallResult.Failure -> result
        }
    }
}
