package com.upb.vamospues.data.remote.vamospues.usuarios

import com.upb.vamospues.data.remote.vamospues.common.ApiEnvelope
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface PerfilApiService {
    @POST("functions/vp2-me")
    suspend fun obtenerMiPerfil(
        @Body solicitud: SolicitudAutenticada<Map<String, String>>,
    ): Response<ApiEnvelope<MiPerfilDto>>

    @POST("functions/vp2-crear-mi-perfil")
    suspend fun crearMiPerfil(
        @Body solicitud: SolicitudAutenticada<CrearPerfilDatosDto>,
    ): Response<ApiEnvelope<MiPerfilDto>>

    @POST("functions/vp2-actualizar-mi-perfil")
    suspend fun actualizarMiPerfil(
        @Body solicitud: SolicitudAutenticada<ActualizarPerfilDatosDto>,
    ): Response<ApiEnvelope<MiPerfilDto>>
}
