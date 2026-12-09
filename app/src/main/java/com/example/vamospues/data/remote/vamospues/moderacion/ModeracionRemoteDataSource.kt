package com.example.vamospues.data.remote.vamospues.moderacion

import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.data.remote.vamospues.common.ApiCallExecutor
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.DecisionDto

class ModeracionRemoteDataSource(private val service: ModeracionApiService) {
    suspend fun listarPendientes(usuarioId: String): ApiCallResult<List<LobbyPendienteDto?>> =
        ApiCallExecutor.execute { service.listarPendientes(usuarioId) }

    suspend fun revisarLobby(
        id: String,
        usuarioId: String,
        decision: DecisionDto,
    ): ApiCallResult<LobbyRevisadoDto> =
        ApiCallExecutor.execute { service.revisarLobby(id, usuarioId, decision) }

    companion object {
        fun crear(): ModeracionRemoteDataSource = ModeracionRemoteDataSource(
            RetrofitClient.crearVamosPues().create(ModeracionApiService::class.java),
        )
    }
}
