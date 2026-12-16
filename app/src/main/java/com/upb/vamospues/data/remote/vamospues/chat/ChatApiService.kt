package com.upb.vamospues.data.remote.vamospues.chat

import com.upb.vamospues.data.remote.vamospues.common.ApiEnvelope
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST

internal interface ChatApiService {
    @POST("functions/vp2-get-mensajes")
    suspend fun obtener(
        @Body solicitud: SolicitudAutenticada<ObtenerMensajesDto>,
    ): Response<ApiEnvelope<PaginaChatDto>>

    @POST("functions/vp2-enviar-mensaje")
    suspend fun enviar(
        @Body solicitud: SolicitudAutenticada<EnviarMensajeDto>,
    ): Response<ApiEnvelope<MensajeChatDto>>
}
