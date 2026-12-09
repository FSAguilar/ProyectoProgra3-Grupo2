package com.example.vamospues.data.remote.vamospues.usuarios

import com.example.vamospues.data.remote.vamospues.common.ApiEnvelope
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

interface UsuariosApiService {
    @GET("functions/get-usuarios")
    suspend fun listar(): Response<ApiEnvelope<List<UsuarioDto>>>

    @GET("functions/get-usuario")
    suspend fun obtener(@Query("id") id: String): Response<ApiEnvelope<UsuarioDto>>

    @POST("functions/crear-usuario")
    suspend fun crear(@Body datos: CrearUsuarioDto): Response<ApiEnvelope<UsuarioDto>>

    @POST("functions/actualizar-usuario")
    suspend fun actualizar(
        @Query("id") id: String,
        @Body datos: ActualizarUsuarioDto,
    ): Response<ApiEnvelope<UsuarioDto>>

    @POST("functions/eliminar-usuario")
    suspend fun eliminar(@Query("id") id: String): Response<ApiEnvelope<UsuarioDto>>
}
