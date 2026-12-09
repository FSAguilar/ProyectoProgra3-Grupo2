package com.example.vamospues.data.remote.vamospues.participaciones

import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.data.remote.vamospues.common.ApiCallExecutor
import com.example.vamospues.data.remote.vamospues.common.DecisionDto

class ParticipacionesRemoteDataSource(
    private val service: ParticipacionesApiService,
) {
    suspend fun listar(lobbyId: String, usuarioId: String) =
        ApiCallExecutor.execute { service.listar(lobbyId, usuarioId) }

    suspend fun crear(body: CrearParticipacionDto) =
        ApiCallExecutor.execute { service.crear(body) }

    suspend fun cancelar(lobbyId: String, usuarioId: String) =
        ApiCallExecutor.execute { service.actualizar(lobbyId, usuarioId) }

    suspend fun eliminar(lobbyId: String, usuarioId: String) =
        ApiCallExecutor.execute { service.eliminar(lobbyId, usuarioId) }

    suspend fun resolver(
        lobbyId: String,
        organizadorId: String,
        participanteId: String,
        aprobar: Boolean,
    ) = ApiCallExecutor.execute {
        service.resolver(lobbyId, organizadorId, participanteId, DecisionDto(aprobar))
    }

    companion object {
        fun crear() = ParticipacionesRemoteDataSource(
            RetrofitClient.crearVamosPues().create(ParticipacionesApiService::class.java),
        )
    }
}
