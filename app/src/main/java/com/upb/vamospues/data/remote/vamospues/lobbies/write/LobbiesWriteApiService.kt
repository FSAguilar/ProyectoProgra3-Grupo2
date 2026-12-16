package com.upb.vamospues.data.remote.vamospues.lobbies.write

import com.upb.vamospues.data.remote.vamospues.common.ApiEnvelope
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface LobbiesWriteApiService {
    @POST("functions/vp2-crear-lobby")
    suspend fun crearLobby(
        @Body solicitud: SolicitudAutenticada<CrearLobbyDto>,
    ): Response<ApiEnvelope<LobbyCreadoDto>>

    @POST("functions/vp2-actualizar-lobby")
    suspend fun actualizarLobby(
        @Body solicitud: SolicitudAutenticada<ActualizarLobbyParamsDto>,
    ): Response<ApiEnvelope<LobbyActualizadoDto>>

    @POST("functions/vp2-cancelar-lobby")
    suspend fun cancelarLobby(@Body solicitud: SolicitudAutenticada<EliminarLobbyDatosDto>): Response<ApiEnvelope<LobbyCanceladoDto>>

    @POST("functions/vp2-eliminar-lobby")
    suspend fun eliminarLobby(
        @Body solicitud: SolicitudAutenticada<EliminarLobbyDatosDto>,
    ): Response<ApiEnvelope<LobbyEliminadoDto>>
}

data class ActualizarLobbyParamsDto(
    val id: String,
    val titulo: String,
    val descripcion: String,
    val categoriaId: String,
    val cupoMaximo: Int,
    val tipoAcceso: String,
    val visibilidad: String,
    val nivel: String,
    val fechaHora: String,
    val zonaId: String,
    val latitud: Double,
    val longitud: Double,
    val nombreLugar: String,
    val direccion: String,
    val referencia: String,
)

data class EliminarLobbyDatosDto(
    val id: String,
)
