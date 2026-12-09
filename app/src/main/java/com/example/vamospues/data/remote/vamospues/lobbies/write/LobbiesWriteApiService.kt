package com.example.vamospues.data.remote.vamospues.lobbies.write

import com.example.vamospues.data.remote.vamospues.common.ApiEnvelope
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import retrofit2.http.Query

interface LobbiesWriteApiService {
    @POST("functions/crear-lobby")
    suspend fun crearLobby(
        @Body datos: CrearLobbyDto,
    ): Response<ApiEnvelope<LobbyCreadoDto>>

    @POST("functions/actualizar-lobby")
    suspend fun actualizarLobby(
        @Query("id") id: String,
        @Query("usuarioId") usuarioId: String,
        @Body datos: ActualizarLobbyDto,
    ): Response<ApiEnvelope<LobbyActualizadoDto>>

    @POST("functions/eliminar-lobby")
    suspend fun eliminarLobby(
        @Query("id") id: String,
        @Query("usuarioId") usuarioId: String,
        @Body body: Map<String, String> = emptyMap(),
    ): Response<ApiEnvelope<LobbyEliminadoDto>>
}
