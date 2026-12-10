package com.upb.vamospues.data.remote.vamospues.lobbies.write

import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.data.remote.vamospues.common.ApiCallExecutor
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult

class LobbiesWriteRemoteDataSource(private val service: LobbiesWriteApiService) {
    suspend fun crearLobby(datos: CrearLobbyDto): ApiCallResult<LobbyCreadoDto> =
        ApiCallExecutor.execute { service.crearLobby(datos) }

    suspend fun actualizarLobby(
        id: String,
        usuarioId: String,
        datos: ActualizarLobbyDto,
    ): ApiCallResult<LobbyActualizadoDto> =
        ApiCallExecutor.execute { service.actualizarLobby(id, usuarioId, datos) }

    suspend fun eliminarLobby(
        id: String,
        usuarioId: String,
    ): ApiCallResult<LobbyEliminadoDto> =
        ApiCallExecutor.execute { service.eliminarLobby(id, usuarioId) }

    companion object {
        fun crear(): LobbiesWriteRemoteDataSource = LobbiesWriteRemoteDataSource(
            RetrofitClient.crearVamosPues().create(LobbiesWriteApiService::class.java),
        )
    }
}
