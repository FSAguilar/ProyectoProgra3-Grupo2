package com.upb.vamospues.data.remote.vamospues.moderacion

import com.google.gson.annotations.SerializedName
import com.upb.vamospues.data.remote.vamospues.common.ApiEnvelope
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

interface ModeracionApiService {
    @POST("functions/vp2-get-lobbies-pendientes")
    suspend fun listarPendientes(
        @Body solicitud: SolicitudAutenticada<Map<String, String>>,
    ): Response<ApiEnvelope<List<LobbyPendienteDto?>>>

    @POST("functions/vp2-revisar-lobby")
    suspend fun revisarLobby(
        @Body solicitud: SolicitudAutenticada<RevisarLobbyDatosDto>,
    ): Response<ApiEnvelope<LobbyRevisadoDto>>
}

data class RevisarLobbyDatosDto(
    @SerializedName("id") val id: String,
    @SerializedName("aprobar") val aprobar: Boolean,
    @SerializedName("motivo") val motivo: String? = null,
)
