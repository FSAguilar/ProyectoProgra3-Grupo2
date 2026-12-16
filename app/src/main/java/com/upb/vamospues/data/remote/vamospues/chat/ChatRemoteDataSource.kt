package com.upb.vamospues.data.remote.vamospues.chat

import com.upb.vamospues.data.auth.ProveedorIdToken
import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.data.remote.vamospues.common.ApiCallExecutor
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.ApiEnvelope
import com.upb.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado
import retrofit2.Response
import retrofit2.Retrofit

internal class ChatRemoteDataSource(
    private val service: ChatApiService,
    private val proveedor: ProveedorIdToken,
) {
    suspend fun obtener(sesion: UsuarioAutenticado, datos: ObtenerMensajesDto) =
        autenticada(sesion) { service.obtener(SolicitudAutenticada(it, datos)) }

    suspend fun enviar(sesion: UsuarioAutenticado, datos: EnviarMensajeDto) =
        autenticada(sesion) { service.enviar(SolicitudAutenticada(it, datos)) }

    private suspend fun <T> autenticada(
        sesion: UsuarioAutenticado,
        llamar: suspend (String) -> Response<ApiEnvelope<T>>,
    ): ApiCallResult<T> = when (val token = proveedor.obtenerIdToken(sesion)) {
        is Resultado.Exito -> ApiCallExecutor.execute { llamar(token.datos) }
        is Resultado.Error -> ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
    }

    companion object {
        fun crear(proveedor: ProveedorIdToken, retrofit: Retrofit = RetrofitClient.crearVamosPuesAutenticado()) =
            ChatRemoteDataSource(retrofit.create(ChatApiService::class.java), proveedor)
    }
}
