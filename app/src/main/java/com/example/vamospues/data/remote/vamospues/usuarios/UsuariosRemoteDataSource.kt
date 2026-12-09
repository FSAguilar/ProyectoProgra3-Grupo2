package com.example.vamospues.data.remote.vamospues.usuarios

import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.data.remote.vamospues.common.ApiCallExecutor

class UsuariosRemoteDataSource(private val service: UsuariosApiService) {
    suspend fun listar() = ApiCallExecutor.execute { service.listar() }

    suspend fun obtener(id: String) = ApiCallExecutor.execute { service.obtener(id) }

    suspend fun crear(datos: CrearUsuarioDto) = ApiCallExecutor.execute { service.crear(datos) }

    suspend fun actualizar(id: String, datos: ActualizarUsuarioDto) =
        ApiCallExecutor.execute { service.actualizar(id, datos) }

    suspend fun eliminar(id: String) = ApiCallExecutor.execute { service.eliminar(id) }

    companion object {
        fun crear() = UsuariosRemoteDataSource(
            RetrofitClient.crearVamosPues().create(UsuariosApiService::class.java),
        )
    }
}
