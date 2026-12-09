package com.example.vamospues.data

import com.example.vamospues.data.mappers.aDominio
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.example.vamospues.data.remote.vamospues.usuarios.CrearUsuarioDto
import com.example.vamospues.data.remote.vamospues.usuarios.UsuarioDto
import com.example.vamospues.data.remote.vamospues.usuarios.UsuariosRemoteDataSource
import com.example.vamospues.model.Usuario
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class IdentidadPruebaRemota(
    private val usuarios: UsuariosRemoteDataSource,
) : SelectorIdentidadPrueba {
    private val bloqueo = Any()
    private var generacion = 0L
    private val usuario = MutableStateFlow<Usuario?>(null)
    private val sesion = usuario.asStateFlow()

    override fun observarUsuarioActual() = sesion

    override suspend fun obtenerUsuarioActual(): Usuario? = sesion.value

    override suspend fun seleccionar(numero: Int): Resultado<Unit> = resolver(numero, crearSiFalta = false)

    override suspend fun crearPerfil(numero: Int): Resultado<Unit> = resolver(numero, crearSiFalta = true)

    override fun salir() {
        synchronized(bloqueo) {
            generacion++
            usuario.value = null
        }
    }

    private suspend fun resolver(numero: Int, crearSiFalta: Boolean): Resultado<Unit> {
        val perfil = perfilFicticio(numero) ?: return Resultado.Error("Perfil de prueba no disponible.")
        val solicitud = synchronized(bloqueo) {
            usuario.value = null
            ++generacion
        }

        var respuesta = usuarios.obtener(perfil.id)
        verificarVigencia(solicitud)
        if (respuesta.esPerfilInexistente()) {
            if (!crearSiFalta) return Resultado.Error("El perfil de prueba no existe. Puedes solicitar su creación.")

            respuesta = usuarios.crear(CrearUsuarioDto(perfil.id, perfil.nombre, email = ""))
            verificarVigencia(solicitud)
            if (respuesta is ApiCallResult.Failure && respuesta.httpStatus == 409) {
                respuesta = usuarios.obtener(perfil.id)
                verificarVigencia(solicitud)
            }
        }

        val seleccionado = when (respuesta) {
            is ApiCallResult.Failure -> return Resultado.Error(respuesta.mensajeDeIdentidad())
            is ApiCallResult.Success -> respuesta.data.payload
                ?.takeIf { it.id == perfil.id }
                ?.let {
                    try {
                        it.aDominio()
                    } catch (_: IllegalArgumentException) {
                        null
                    }
                }
                ?: return Resultado.Error("La API devolvió un perfil de prueba inválido.")
        }

        val contexto = currentCoroutineContext()
        synchronized(bloqueo) {
            contexto.ensureActive()
            comprobarGeneracion(solicitud)
            usuario.value = seleccionado
        }
        return Resultado.Exito(Unit)
    }

    private suspend fun verificarVigencia(solicitud: Long) {
        currentCoroutineContext().ensureActive()
        synchronized(bloqueo) { comprobarGeneracion(solicitud) }
    }

    private fun comprobarGeneracion(solicitud: Long) {
        if (solicitud != generacion) throw CancellationException("La selección de perfil cambió.")
    }
}

private fun ApiCallResult<UsuarioDto>.esPerfilInexistente(): Boolean =
    this is ApiCallResult.Failure && kind == ApiFailureKind.BUSINESS &&
        httpStatus == 404 && data?.code == "USER_NOT_FOUND"

private fun ApiCallResult.Failure.mensajeDeIdentidad(): String = when (kind) {
    ApiFailureKind.BUSINESS -> data?.message ?: "No se pudo seleccionar el perfil de prueba."
    ApiFailureKind.ACCESS_UNAVAILABLE -> "El acceso a VamosPues no está disponible."
    ApiFailureKind.IO -> "No se pudo conectar con VamosPues."
    ApiFailureKind.INVALID_JSON -> "VamosPues devolvió una respuesta inválida."
    ApiFailureKind.GATEWAY, ApiFailureKind.ORIGIN_REJECTED -> "No se pudo consultar el perfil en VamosPues."
}
