package com.upb.vamospues.data.remote.vamospues.lobbies.read

import com.upb.vamospues.data.remote.vamospues.common.ApiEnvelope
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface LobbiesLecturaApiService {
    @GET("functions/get-lobbies")
    suspend fun listarLobbies(): Response<ApiEnvelope<List<LobbyDto?>>>

    @POST("functions/vp2-get-lobby")
    suspend fun obtenerLobby(
        @Body solicitud: SolicitudAutenticada<ObtenerLobbyDatosDto>,
    ): Response<ApiEnvelope<LobbyDetalleDto>>

    @GET("functions/get-lobbies-categoria")
    suspend fun listarPorCategoria(
        @Query("categoriaId") categoriaId: String,
    ): Response<ApiEnvelope<List<LobbyCategoriaDto?>>>

    @GET("functions/get-lobbies-detalle")
    suspend fun listarDetalleAdministrativo(): Response<ApiEnvelope<List<LobbyAdministrativoDto?>>>

    @POST("functions/vp2-get-lobbies-categoria")
    suspend fun listarPorCategoriaAutenticado(@Body solicitud: SolicitudAutenticada<Map<String, String>>): Response<ApiEnvelope<List<LobbyCategoriaDto?>>>

    @POST("functions/vp2-get-lobbies-detalle")
    suspend fun listarDetalleAdministrativoAutenticado(@Body solicitud: SolicitudAutenticada<Map<String, String>>): Response<ApiEnvelope<List<LobbyAdministrativoDto?>>>

    @GET("functions/get-lobbies-publicos-activos")
    suspend fun listarPublicosActivosLegacy(): Response<ApiEnvelope<List<LobbyPublicoDto?>>>

    @POST("functions/vp2-get-lobbies-publicos-activos")
    suspend fun listarPublicosActivos(
        @Body solicitud: SolicitudAutenticada<Map<String, String>>,
    ): Response<ApiEnvelope<List<LobbyPublicoDto?>>>

    @POST("functions/vp2-get-mis-lobbies")
    suspend fun listarMisLobbies(
        @Body solicitud: SolicitudAutenticada<Map<String, String>>,
    ): Response<ApiEnvelope<List<MisLobbyDto?>>>
}

data class ObtenerLobbyDatosDto(val id: String)
