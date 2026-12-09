package com.example.vamospues.data.remote.vamospues.moderacion

import com.example.vamospues.data.remote.vamospues.common.ApiEnvelope
import com.example.vamospues.data.remote.vamospues.common.DecisionDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface ModeracionApiService {
    @GET("functions/get-lobbies-pendientes")
    suspend fun listarPendientes(
        @Query("usuarioId") usuarioId: String,
    ): Response<ApiEnvelope<List<LobbyPendienteDto?>>>

    @POST("functions/revisar-lobby")
    suspend fun revisarLobby(
        @Query("id") id: String,
        @Query("usuarioId") usuarioId: String,
        @Body decision: DecisionDto,
    ): Response<ApiEnvelope<LobbyRevisadoDto>>
}
