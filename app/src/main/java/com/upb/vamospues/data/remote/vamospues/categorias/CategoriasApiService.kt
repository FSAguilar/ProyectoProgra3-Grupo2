package com.upb.vamospues.data.remote.vamospues.categorias

import com.upb.vamospues.data.remote.vamospues.common.ApiEnvelope
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

/** Edge Functions de categorías. Las rutas son relativas a `/v2/`, sin barra inicial. */
interface CategoriasApiService {
    @GET("functions/get-categorias")
    suspend fun listar(): Response<ApiEnvelope<List<CategoriaDto?>>>

    @GET("functions/get-categoria")
    suspend fun obtener(@Query("id") id: String): Response<ApiEnvelope<CategoriaDto>>

    @POST("functions/crear-categoria")
    suspend fun crear(@Body datos: CrearCategoriaDto): Response<ApiEnvelope<CategoriaDto>>

    @POST("functions/actualizar-categoria")
    suspend fun actualizar(
        @Query("id") id: String,
        @Body datos: ActualizarCategoriaDto,
    ): Response<ApiEnvelope<CategoriaDto>>

    /** El cuerpo es opcional según OpenAPI; se envía sin cuerpo, igual que `eliminar-usuario`. */
    @POST("functions/eliminar-categoria")
    suspend fun eliminar(@Query("id") id: String): Response<ApiEnvelope<CategoriaDto>>

    @POST("functions/vp2-get-categorias")
    suspend fun listarAutenticado(@Body solicitud: SolicitudAutenticada<Map<String, String>>): Response<ApiEnvelope<List<CategoriaDto?>>>

    @POST("functions/vp2-get-categoria")
    suspend fun obtenerAutenticado(@Body solicitud: SolicitudAutenticada<Map<String, String>>): Response<ApiEnvelope<CategoriaDto>>
    @POST("functions/vp2-crear-categoria")
    suspend fun crearAutenticado(@Body solicitud: SolicitudAutenticada<CrearCategoriaDto>): Response<ApiEnvelope<CategoriaDto>>

    @POST("functions/vp2-actualizar-categoria")
    suspend fun actualizarAutenticado(@Body solicitud: SolicitudAutenticada<ActualizarCategoriaDatosDto>): Response<ApiEnvelope<CategoriaDto>>

    @POST("functions/vp2-eliminar-categoria")
    suspend fun eliminarAutenticado(@Body solicitud: SolicitudAutenticada<Map<String, String>>): Response<ApiEnvelope<CategoriaDto>>
}

data class ActualizarCategoriaDatosDto(val id: String, val nombre: String, val requiereVerificacionEdad: Int)
