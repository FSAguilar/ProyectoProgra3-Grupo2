package com.example.vamospues.data.remote.vamospues.categorias

import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.data.remote.vamospues.common.ApiCallExecutor

/**
 * Acceso HTTP a categorías. Crear, actualizar y eliminar existen como capa de datos
 * administrativa y de prueba; ninguna pantalla los expone.
 */
class CategoriasRemoteDataSource(private val service: CategoriasApiService) {
    suspend fun listar() = ApiCallExecutor.execute { service.listar() }

    suspend fun obtener(id: String) = ApiCallExecutor.execute { service.obtener(id) }

    suspend fun crear(datos: CrearCategoriaDto) = ApiCallExecutor.execute { service.crear(datos) }

    suspend fun actualizar(id: String, datos: ActualizarCategoriaDto) =
        ApiCallExecutor.execute { service.actualizar(id, datos) }

    suspend fun eliminar(id: String) = ApiCallExecutor.execute { service.eliminar(id) }

    companion object {
        fun crear() = CategoriasRemoteDataSource(
            RetrofitClient.crearVamosPues().create(CategoriasApiService::class.java),
        )
    }
}
