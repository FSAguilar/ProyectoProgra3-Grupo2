package com.upb.vamospues.data.remote.vamospues.categorias

import com.upb.vamospues.data.auth.ProveedorIdToken
import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.data.remote.vamospues.common.ApiCallExecutor
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado

/**
 * Acceso HTTP a categorías. Crear, actualizar y eliminar existen como capa de datos
 * administrativa y de prueba; ninguna pantalla los expone.
 */
class CategoriasRemoteDataSource(
    private val service: CategoriasApiService,
    private val proveedorToken: ProveedorIdToken? = null,
) {
    suspend fun listar(identidad: UsuarioAutenticado? = null) = if (proveedorToken != null && identidad != null) {
        withToken(identidad) { service.listarAutenticado(SolicitudAutenticada(it, emptyMap())) }
    } else ApiCallExecutor.execute { service.listar() }

    suspend fun obtener(id: String, identidad: UsuarioAutenticado? = null) = if (proveedorToken != null && identidad != null) {
        withToken(identidad) { service.obtenerAutenticado(SolicitudAutenticada(it, mapOf("id" to id))) }
    } else ApiCallExecutor.execute { service.obtener(id) }

    suspend fun crear(datos: CrearCategoriaDto) = ApiCallExecutor.execute { service.crear(datos) }

    suspend fun actualizar(id: String, datos: ActualizarCategoriaDto) =
        ApiCallExecutor.execute { service.actualizar(id, datos) }

    suspend fun eliminar(id: String) = ApiCallExecutor.execute { service.eliminar(id) }

    companion object {
        fun crear(proveedorToken: ProveedorIdToken? = null) = CategoriasRemoteDataSource(
            RetrofitClient.crearVamosPuesSinAuth().create(CategoriasApiService::class.java),
            proveedorToken,
        )
    }

    private suspend fun <T> withToken(
        identidad: UsuarioAutenticado,
        llamada: suspend (String) -> retrofit2.Response<com.upb.vamospues.data.remote.vamospues.common.ApiEnvelope<T>>,
    ): ApiCallResult<T> = when (val resultado = proveedorToken!!.obtenerIdToken(identidad)) {
        is Resultado.Error -> ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        is Resultado.Exito -> ApiCallExecutor.execute { llamada(resultado.datos) }
    }
}
