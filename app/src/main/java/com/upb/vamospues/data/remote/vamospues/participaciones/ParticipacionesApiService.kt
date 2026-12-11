package com.upb.vamospues.data.remote.vamospues.participaciones

import com.upb.vamospues.data.remote.vamospues.common.ApiEnvelope
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface ParticipacionesApiService {
    @POST("functions/vp2-get-participaciones")
    suspend fun listar(
        @Body solicitud: SolicitudAutenticada<GetParticipacionesDatosDto>,
    ): Response<ApiEnvelope<List<ParticipacionDetalleDto?>>>

    @POST("functions/vp2-crear-participacion")
    suspend fun crear(
        @Body solicitud: SolicitudAutenticada<CrearParticipacionDatosDto>,
    ): Response<ApiEnvelope<ParticipacionDto>>

    @POST("functions/vp2-actualizar-participacion")
    suspend fun cancelar(@Body solicitud: SolicitudAutenticada<EliminarParticipacionDatosDto>): Response<ApiEnvelope<ParticipacionDto>>

    @POST("functions/vp2-eliminar-participacion")
    suspend fun eliminar(
        @Body solicitud: SolicitudAutenticada<EliminarParticipacionDatosDto>,
    ): Response<ApiEnvelope<ParticipacionDto>>

    @POST("functions/vp2-resolver-solicitud")
    suspend fun resolver(
        @Body solicitud: SolicitudAutenticada<ResolverSolicitudDatosDto>,
    ): Response<ApiEnvelope<ParticipacionDto>>
}

data class GetParticipacionesDatosDto(val lobbyId: String)
data class CrearParticipacionDatosDto(val lobbyId: String, val codigoInvitacion: String? = null)
data class EliminarParticipacionDatosDto(val lobbyId: String)
data class ResolverSolicitudDatosDto(
    val lobbyId: String,
    val participanteId: String,
    val aprobar: Boolean,
)
