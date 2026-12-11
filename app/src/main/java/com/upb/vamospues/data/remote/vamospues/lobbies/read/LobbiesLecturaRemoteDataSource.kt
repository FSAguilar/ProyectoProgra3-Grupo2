package com.upb.vamospues.data.remote.vamospues.lobbies.read

import com.upb.vamospues.data.auth.ProveedorIdToken
import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.data.remote.vamospues.common.ApiCallExecutor
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.ApiEnvelope
import com.upb.vamospues.data.remote.vamospues.common.ApiFailureKind
import retrofit2.Response
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado

class LobbiesLecturaRemoteDataSource(
    private val service: LobbiesLecturaApiService,
    private val proveedorToken: ProveedorIdToken? = null,
) {
    suspend fun listarLobbies() =
        if (proveedorToken != null) ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        else ApiCallExecutor.execute { service.listarLobbies() }

    suspend fun obtenerLobby(id: String, usuarioId: String, identidad: UsuarioAutenticado? = null) =
        conToken(identidad) { service.obtenerLobby(SolicitudAutenticada(it, ObtenerLobbyDatosDto(id))) }

    suspend fun listarPorCategoria(categoriaId: String, identidad: UsuarioAutenticado? = null) =
        if (proveedorToken == null) ApiCallExecutor.execute { service.listarPorCategoria(categoriaId) }
        else conToken(identidad) {
            service.listarPorCategoriaAutenticado(SolicitudAutenticada(it, mapOf("categoriaId" to categoriaId)))
        }

    suspend fun listarDetalleAdministrativo(identidad: UsuarioAutenticado? = null) =
        if (proveedorToken == null) ApiCallExecutor.execute { service.listarDetalleAdministrativo() }
        else conToken(identidad) {
            service.listarDetalleAdministrativoAutenticado(SolicitudAutenticada(it, emptyMap()))
        }

    suspend fun listarPublicosActivos(identidad: UsuarioAutenticado? = null) =
        if (proveedorToken == null) ApiCallExecutor.execute { service.listarPublicosActivosLegacy() }
        else conToken(identidad) { service.listarPublicosActivos(SolicitudAutenticada(it, emptyMap())) }

    suspend fun listarMisLobbies(usuarioId: String, identidad: UsuarioAutenticado? = null) =
        conToken(identidad) { service.listarMisLobbies(SolicitudAutenticada(it, emptyMap())) }

    private suspend fun <T> conToken(
        identidad: UsuarioAutenticado?,
        llamada: suspend (String) -> Response<ApiEnvelope<T>>,
    ): ApiCallResult<T> {
        val proveedor = proveedorToken ?: return ApiCallExecutor.execute { llamada("") }
        if (identidad == null) return ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        return when (val token = proveedor.obtenerIdToken(identidad)) {
            is Resultado.Error -> ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
            is Resultado.Exito -> ApiCallExecutor.execute { llamada(token.datos) }
        }
    }

    companion object {
        fun crear(
            proveedorToken: ProveedorIdToken? = null,
            retrofit: retrofit2.Retrofit = RetrofitClient.crearVamosPuesSinAuth(),
        ) = LobbiesLecturaRemoteDataSource(retrofit.create(LobbiesLecturaApiService::class.java), proveedorToken)
    }
}
