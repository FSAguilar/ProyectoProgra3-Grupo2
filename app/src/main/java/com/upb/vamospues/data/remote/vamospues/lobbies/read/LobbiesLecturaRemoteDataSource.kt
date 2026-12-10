package com.upb.vamospues.data.remote.vamospues.lobbies.read

import com.upb.vamospues.data.auth.ProveedorIdToken
import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.data.remote.vamospues.common.ApiCallExecutor
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado

class LobbiesLecturaRemoteDataSource(
    private val service: LobbiesLecturaApiService,
    private val proveedorToken: ProveedorIdToken? = null,
) {
    suspend fun listarLobbies() = ApiCallExecutor.execute { service.listarLobbies() }

    suspend fun obtenerLobby(id: String, usuarioId: String, identidad: UsuarioAutenticado? = null) =
        if (proveedorToken != null && identidad != null) {
            when (val tokenResult = proveedorToken.obtenerIdToken(identidad)) {
                is Resultado.Error -> ApiCallExecutor.execute { service.obtenerLobby(SolicitudAutenticada("", ObtenerLobbyDatosDto(id))) }
                is Resultado.Exito -> ApiCallExecutor.execute { service.obtenerLobby(SolicitudAutenticada(tokenResult.datos, ObtenerLobbyDatosDto(id))) }
            }
        } else {
            ApiCallExecutor.execute { service.obtenerLobby(SolicitudAutenticada("", ObtenerLobbyDatosDto(id))) }
        }

    suspend fun listarPorCategoria(categoriaId: String) =
        ApiCallExecutor.execute { service.listarPorCategoria(categoriaId) }

    suspend fun listarDetalleAdministrativo() =
        ApiCallExecutor.execute { service.listarDetalleAdministrativo() }

    suspend fun listarPublicosActivos(identidad: UsuarioAutenticado? = null) =
        if (proveedorToken != null && identidad != null) {
            when (val tokenResult = proveedorToken.obtenerIdToken(identidad)) {
                is Resultado.Error -> ApiCallExecutor.execute { service.listarPublicosActivosLegacy() }
                is Resultado.Exito -> ApiCallExecutor.execute { service.listarPublicosActivos(SolicitudAutenticada(tokenResult.datos, emptyMap())) }
            }
        } else {
            ApiCallExecutor.execute { service.listarPublicosActivosLegacy() }
        }

    suspend fun listarMisLobbies(usuarioId: String, identidad: UsuarioAutenticado? = null) =
        if (proveedorToken != null && identidad != null) {
            when (val tokenResult = proveedorToken.obtenerIdToken(identidad)) {
                is Resultado.Error -> ApiCallExecutor.execute { service.listarMisLobbies(SolicitudAutenticada("", emptyMap())) }
                is Resultado.Exito -> ApiCallExecutor.execute { service.listarMisLobbies(SolicitudAutenticada(tokenResult.datos, emptyMap())) }
            }
        } else {
            ApiCallExecutor.execute { service.listarMisLobbies(SolicitudAutenticada("", emptyMap())) }
        }

    companion object {
        fun crear(proveedorToken: ProveedorIdToken? = null) = LobbiesLecturaRemoteDataSource(
            RetrofitClient.crearVamosPuesSinAuth().create(LobbiesLecturaApiService::class.java),
            proveedorToken,
        )
    }
}
