package com.upb.vamospues.data.remote.vamospues.moderacion

import com.upb.vamospues.data.auth.ProveedorIdToken
import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.data.remote.vamospues.common.ApiCallExecutor
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado

class ModeracionRemoteDataSource(
    private val service: ModeracionApiService,
    private val proveedorToken: ProveedorIdToken? = null,
) {
    suspend fun listarPendientes(
        identidad: UsuarioAutenticado? = null,
    ): ApiCallResult<List<LobbyPendienteDto?>> {
        val token = obtenerToken(identidad) ?: return ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        return ApiCallExecutor.execute { service.listarPendientes(SolicitudAutenticada(token, emptyMap())) }
    }

    suspend fun revisarLobby(
        id: String,
        aprobar: Boolean,
        identidad: UsuarioAutenticado? = null,
        motivo: String? = null,
    ): ApiCallResult<LobbyRevisadoDto> {
        if (id.isBlank()) return ApiCallResult.Failure(ApiFailureKind.INVALID_JSON)
        val token = obtenerToken(identidad) ?: return ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        return ApiCallExecutor.execute {
            service.revisarLobby(SolicitudAutenticada(token, RevisarLobbyDatosDto(id, aprobar, motivo)))
        }
    }

    private suspend fun obtenerToken(identidad: UsuarioAutenticado?): String? {
        if (proveedorToken == null) return ""
        if (identidad == null) return null
        return when (val res = proveedorToken.obtenerIdToken(identidad)) {
            is Resultado.Exito -> res.datos
            is Resultado.Error -> null
        }
    }

    companion object {
        fun crear(
            proveedorToken: ProveedorIdToken? = null,
            retrofit: retrofit2.Retrofit = RetrofitClient.crearVamosPuesSinAuth(),
        ): ModeracionRemoteDataSource =
            ModeracionRemoteDataSource(
                retrofit.create(ModeracionApiService::class.java),
                proveedorToken,
            )
    }
}
