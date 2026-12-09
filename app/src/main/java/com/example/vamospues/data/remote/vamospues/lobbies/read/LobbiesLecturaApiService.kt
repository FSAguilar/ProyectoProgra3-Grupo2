package com.example.vamospues.data.remote.vamospues.lobbies.read

import com.example.vamospues.data.remote.vamospues.common.ApiEnvelope
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Consultas de lobbies. Solo lectura: los comandos viven en `lobbies/write` (C).
 * `get-lobbies` y `get-lobbies-detalle` son administrativos; no se usan para Explorar
 * ni para recuperar datos privados.
 */
interface LobbiesLecturaApiService {
    @GET("functions/get-lobbies")
    suspend fun listarLobbies(): Response<ApiEnvelope<List<LobbyDto?>>>

    @GET("functions/get-lobby")
    suspend fun obtenerLobby(
        @Query("id") id: String,
        @Query("usuarioId") usuarioId: String,
    ): Response<ApiEnvelope<LobbyDetalleDto>>

    @GET("functions/get-lobbies-categoria")
    suspend fun listarPorCategoria(
        @Query("categoriaId") categoriaId: String,
    ): Response<ApiEnvelope<List<LobbyCategoriaDto?>>>

    @GET("functions/get-lobbies-detalle")
    suspend fun listarDetalleAdministrativo(): Response<ApiEnvelope<List<LobbyAdministrativoDto?>>>

    @GET("functions/get-lobbies-publicos-activos")
    suspend fun listarPublicosActivos(): Response<ApiEnvelope<List<LobbyPublicoDto?>>>

    @GET("functions/get-mis-lobbies")
    suspend fun listarMisLobbies(
        @Query("usuarioId") usuarioId: String,
    ): Response<ApiEnvelope<List<MisLobbyDto?>>>
}
