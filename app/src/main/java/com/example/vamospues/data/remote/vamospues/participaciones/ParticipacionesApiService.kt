package com.example.vamospues.data.remote.vamospues.participaciones

import com.example.vamospues.data.remote.vamospues.common.ApiEnvelope
import com.example.vamospues.data.remote.vamospues.common.DecisionDto
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface ParticipacionesApiService {
    @GET("functions/get-participaciones")
    suspend fun listar(
        @Query("lobbyId") lobbyId: String,
        @Query("usuarioId") usuarioId: String,
    ): Response<ApiEnvelope<List<ParticipacionDetalleDto?>>>

    @POST("functions/crear-participacion")
    suspend fun crear(
        @Body body: CrearParticipacionDto,
    ): Response<ApiEnvelope<ParticipacionDto>>

    @POST("functions/actualizar-participacion")
    suspend fun actualizar(
        @Query("lobbyId") lobbyId: String,
        @Query("usuarioId") usuarioId: String,
    ): Response<ApiEnvelope<ParticipacionDto>>

    @POST("functions/eliminar-participacion")
    suspend fun eliminar(
        @Query("lobbyId") lobbyId: String,
        @Query("usuarioId") usuarioId: String,
    ): Response<ApiEnvelope<ParticipacionDto>>

    @POST("functions/resolver-solicitud")
    suspend fun resolver(
        @Query("lobbyId") lobbyId: String,
        @Query("usuarioId") organizadorId: String,
        @Query("participanteId") participanteId: String,
        @Body decision: DecisionDto,
    ): Response<ApiEnvelope<ParticipacionDto>>
}
