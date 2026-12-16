package com.upb.vamospues.data.remote.vamospues.lobbies.write

import com.upb.vamospues.data.auth.ProveedorIdToken
import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.data.remote.vamospues.common.ApiCallExecutor
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado

class LobbiesWriteRemoteDataSource(
    private val service: LobbiesWriteApiService,
    private val proveedorToken: ProveedorIdToken? = null,
) {
    suspend fun crearLobby(
        datos: CrearLobbyDto,
        identidad: UsuarioAutenticado? = null,
    ): ApiCallResult<LobbyCreadoDto> {
        val token = obtenerToken(identidad) ?: return ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        return ApiCallExecutor.execute { service.crearLobby(SolicitudAutenticada(token, datos)) }
    }

    suspend fun actualizarLobby(
        id: String,
        datos: ActualizarLobbyDto,
        identidad: UsuarioAutenticado? = null,
    ): ApiCallResult<LobbyActualizadoDto> {
        val token = obtenerToken(identidad) ?: return ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        val params = ActualizarLobbyParamsDto(
            id = id,
            titulo = datos.titulo,
            descripcion = datos.descripcion,
            categoriaId = datos.categoriaId,
            cupoMaximo = datos.cupoMaximo,
            tipoAcceso = datos.tipoAcceso,
            visibilidad = datos.visibilidad,
            nivel = datos.nivel,
            fechaHora = datos.fechaHora,
            zonaId = datos.zonaId,
            latitud = datos.latitud,
            longitud = datos.longitud,
            nombreLugar = datos.nombreLugar,
            direccion = datos.direccion.orEmpty(),
            referencia = datos.referencia.orEmpty(),
        )
        return ApiCallExecutor.execute { service.actualizarLobby(SolicitudAutenticada(token, params)) }
    }

    suspend fun eliminarLobby(
        id: String,
        identidad: UsuarioAutenticado? = null,
    ): ApiCallResult<LobbyEliminadoDto> {
        val token = obtenerToken(identidad) ?: return ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        return ApiCallExecutor.execute { service.eliminarLobby(SolicitudAutenticada(token, EliminarLobbyDatosDto(id))) }
    }

    suspend fun cancelarLobby(id: String, identidad: UsuarioAutenticado?): ApiCallResult<LobbyCanceladoDto> {
        val token = obtenerToken(identidad) ?: return ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        return ApiCallExecutor.execute { service.cancelarLobby(SolicitudAutenticada(token, EliminarLobbyDatosDto(id))) }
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
        ): LobbiesWriteRemoteDataSource =
            LobbiesWriteRemoteDataSource(
                retrofit.create(LobbiesWriteApiService::class.java),
                proveedorToken,
            )
    }
}
