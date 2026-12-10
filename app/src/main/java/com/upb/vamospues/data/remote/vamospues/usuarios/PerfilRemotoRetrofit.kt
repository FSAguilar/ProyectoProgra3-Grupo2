package com.upb.vamospues.data.remote.vamospues.usuarios

import com.upb.vamospues.data.auth.NotificadorAccesoRestringido
import com.upb.vamospues.data.auth.PerfilPrivado
import com.upb.vamospues.data.auth.PerfilRemoto
import com.upb.vamospues.data.auth.ProveedorIdToken
import com.upb.vamospues.data.mappers.aPerfilPrivado
import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.data.remote.vamospues.common.ApiCallExecutor
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado

class PerfilRemotoRetrofit(
    private val proveedorToken: ProveedorIdToken,
    private val service: PerfilApiService,
    private val notificadorRestringido: NotificadorAccesoRestringido? = null,
) : PerfilRemoto {

    override suspend fun obtenerMiPerfil(identidad: UsuarioAutenticado): Resultado<PerfilPrivado?> {
        val token = when (val tokenResult = proveedorToken.obtenerIdToken(identidad)) {
            is Resultado.Error -> return Resultado.Error(tokenResult.mensaje)
            is Resultado.Exito -> tokenResult.datos
        }

        val apiResult = ApiCallExecutor.execute {
            service.obtenerMiPerfil(SolicitudAutenticada(token, emptyMap()))
        }

        return when (apiResult) {
            is ApiCallResult.Success -> {
                val dto = apiResult.data.payload
                if (dto == null) {
                    Resultado.Error("Respuesta de perfil vacía.")
                } else {
                    try {
                        Resultado.Exito(dto.aPerfilPrivado(identidad))
                    } catch (e: IllegalArgumentException) {
                        Resultado.Error(e.message ?: "Perfil devuelto es inválido.")
                    }
                }
            }
            is ApiCallResult.Failure -> {
                if (apiResult.httpStatus == 404 && apiResult.data?.code == "USER_NOT_FOUND") {
                    Resultado.Exito(null)
                } else {
                    if (apiResult.httpStatus == 403) {
                        notificadorRestringido?.notificarAccesoRestringido()
                    }
                    Resultado.Error(apiResult.data?.message ?: "No se pudo consultar tu perfil.")
                }
            }
        }
    }

    override suspend fun crearMiPerfil(
        identidad: UsuarioAutenticado,
        nombre: String,
    ): Resultado<PerfilPrivado> {
        val token = when (val tokenResult = proveedorToken.obtenerIdToken(identidad)) {
            is Resultado.Error -> return Resultado.Error(tokenResult.mensaje)
            is Resultado.Exito -> tokenResult.datos
        }

        val apiResult = ApiCallExecutor.execute {
            service.crearMiPerfil(SolicitudAutenticada(token, CrearPerfilDatosDto(nombre)))
        }

        return when (apiResult) {
            is ApiCallResult.Success -> {
                val dto = apiResult.data.payload
                if (dto == null) {
                    Resultado.Error("Respuesta al crear perfil vacía.")
                } else {
                    try {
                        Resultado.Exito(dto.aPerfilPrivado(identidad))
                    } catch (e: IllegalArgumentException) {
                        Resultado.Error(e.message ?: "Perfil creado es inválido.")
                    }
                }
            }
            is ApiCallResult.Failure -> {
                if (apiResult.httpStatus == 403) {
                    notificadorRestringido?.notificarAccesoRestringido()
                }
                Resultado.Error(apiResult.data?.message ?: "No se pudo crear tu perfil.")
            }
        }
    }

    override suspend fun actualizarMiPerfil(
        identidad: UsuarioAutenticado,
        nombre: String,
    ): Resultado<PerfilPrivado> {
        val token = when (val tokenResult = proveedorToken.obtenerIdToken(identidad)) {
            is Resultado.Error -> return Resultado.Error(tokenResult.mensaje)
            is Resultado.Exito -> tokenResult.datos
        }

        val apiResult = ApiCallExecutor.execute {
            service.actualizarMiPerfil(SolicitudAutenticada(token, ActualizarPerfilDatosDto(nombre)))
        }

        return when (apiResult) {
            is ApiCallResult.Success -> {
                val dto = apiResult.data.payload
                if (dto == null) {
                    Resultado.Error("Respuesta al actualizar perfil vacía.")
                } else {
                    try {
                        Resultado.Exito(dto.aPerfilPrivado(identidad))
                    } catch (e: IllegalArgumentException) {
                        Resultado.Error(e.message ?: "Perfil actualizado es inválido.")
                    }
                }
            }
            is ApiCallResult.Failure -> {
                if (apiResult.httpStatus == 403) {
                    notificadorRestringido?.notificarAccesoRestringido()
                }
                Resultado.Error(apiResult.data?.message ?: "No se pudo actualizar tu perfil.")
            }
        }
    }

    companion object {
        fun crear(
            proveedorToken: ProveedorIdToken,
            notificadorRestringido: NotificadorAccesoRestringido? = null,
        ) = PerfilRemotoRetrofit(
            proveedorToken = proveedorToken,
            service = RetrofitClient.crearVamosPuesAutenticado().create(PerfilApiService::class.java),
            notificadorRestringido = notificadorRestringido,
        )
    }
}
