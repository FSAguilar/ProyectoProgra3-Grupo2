package com.example.vamospues.data.remote.vamospues.lobbies.read

import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.data.remote.vamospues.common.ApiCallExecutor

class LobbiesLecturaRemoteDataSource(private val service: LobbiesLecturaApiService) {
    suspend fun listarLobbies() = ApiCallExecutor.execute { service.listarLobbies() }

    suspend fun obtenerLobby(id: String, usuarioId: String) =
        ApiCallExecutor.execute { service.obtenerLobby(id, usuarioId) }

    suspend fun listarPorCategoria(categoriaId: String) =
        ApiCallExecutor.execute { service.listarPorCategoria(categoriaId) }

    suspend fun listarDetalleAdministrativo() =
        ApiCallExecutor.execute { service.listarDetalleAdministrativo() }

    suspend fun listarPublicosActivos() = ApiCallExecutor.execute { service.listarPublicosActivos() }

    suspend fun listarMisLobbies(usuarioId: String) =
        ApiCallExecutor.execute { service.listarMisLobbies(usuarioId) }

    companion object {
        fun crear() = LobbiesLecturaRemoteDataSource(
            RetrofitClient.crearVamosPues().create(LobbiesLecturaApiService::class.java),
        )
    }
}
