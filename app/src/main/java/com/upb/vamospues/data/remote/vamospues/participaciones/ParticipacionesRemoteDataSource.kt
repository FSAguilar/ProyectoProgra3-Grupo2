package com.upb.vamospues.data.remote.vamospues.participaciones

import com.upb.vamospues.data.auth.ProveedorIdToken
import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.data.remote.vamospues.common.ApiCallExecutor
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado

class ParticipacionesRemoteDataSource(
    private val service: ParticipacionesApiService,
    private val proveedorToken: ProveedorIdToken? = null,
) {
    suspend fun listar(
        lobbyId: String,
        identidad: UsuarioAutenticado? = null,
    ): ApiCallResult<List<ParticipacionDetalleDto?>> {
        val token = obtenerToken(identidad) ?: return ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        return ApiCallExecutor.execute { service.listar(SolicitudAutenticada(token, GetParticipacionesDatosDto(lobbyId))) }
    }

    suspend fun crear(
        lobbyId: String,
        codigoInvitacion: String? = null,
        identidad: UsuarioAutenticado? = null,
    ): ApiCallResult<ParticipacionDto> {
        val token = obtenerToken(identidad) ?: return ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        return ApiCallExecutor.execute {
            service.crear(SolicitudAutenticada(token, CrearParticipacionDatosDto(lobbyId, codigoInvitacion)))
        }
    }

    suspend fun cancelar(lobbyId: String, identidad: UsuarioAutenticado?): ApiCallResult<ParticipacionDto> {
        val token = obtenerToken(identidad) ?: return ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        return ApiCallExecutor.execute { service.cancelar(SolicitudAutenticada(token, EliminarParticipacionDatosDto(lobbyId))) }
    }

    suspend fun eliminar(
        lobbyId: String,
        identidad: UsuarioAutenticado? = null,
    ): ApiCallResult<ParticipacionDto> {
        val token = obtenerToken(identidad) ?: return ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        return ApiCallExecutor.execute { service.eliminar(SolicitudAutenticada(token, EliminarParticipacionDatosDto(lobbyId))) }
    }

    suspend fun resolver(
        lobbyId: String,
        participanteId: String,
        aprobar: Boolean,
        identidad: UsuarioAutenticado? = null,
    ): ApiCallResult<ParticipacionDto> {
        val token = obtenerToken(identidad) ?: return ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        return ApiCallExecutor.execute {
            service.resolver(SolicitudAutenticada(token, ResolverSolicitudDatosDto(lobbyId, participanteId, aprobar)))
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
        ) = ParticipacionesRemoteDataSource(
            retrofit.create(ParticipacionesApiService::class.java),
            proveedorToken,
        )
    }
}
