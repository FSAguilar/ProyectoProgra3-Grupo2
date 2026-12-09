package com.example.vamospues.data.remote.vamospues.lobbies.read

import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.ApiData
import com.example.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.util.Resultado
import java.time.DateTimeException

internal const val CODIGO_OK = "OK"
internal const val CODIGO_LOBBY_NOT_FOUND = "LOBBY_NOT_FOUND"

/**
 * Valida el éxito de una lectura (HTTP 200, código `OK`, payload presente) y transforma el
 * payload. Un payload incompleto o inválido se convierte en `INVALID_JSON` (error de contrato)
 * conservando el estado HTTP; los fallos de transporte o de negocio se propagan sin cambios.
 */
internal fun <D, T> ApiCallResult<D>.mapearLectura(transformar: (D) -> T): ApiCallResult<T> =
    when (this) {
        is ApiCallResult.Failure -> this
        is ApiCallResult.Success -> {
            val payload = data.payload
            if (httpStatus != 200 || data.code != CODIGO_OK || payload == null) {
                errorDeContrato()
            } else {
                try {
                    ApiCallResult.Success(
                        httpStatus,
                        ApiData(true, data.code, data.message, transformar(payload)),
                        metadata,
                    )
                } catch (_: IllegalArgumentException) {
                    errorDeContrato()
                } catch (_: DateTimeException) {
                    errorDeContrato()
                }
            }
        }
    }

private fun ApiCallResult.Success<*>.errorDeContrato() =
    ApiCallResult.Failure(ApiFailureKind.INVALID_JSON, httpStatus, metadata = metadata)

/** 404 de negocio `LOBBY_NOT_FOUND`: lobby inexistente o no visible para el actor. */
fun ApiCallResult<*>.esLobbyNoEncontrado(): Boolean =
    this is ApiCallResult.Failure &&
        kind == ApiFailureKind.BUSINESS &&
        httpStatus == 404 &&
        data?.code == CODIGO_LOBBY_NOT_FOUND

/** Mensaje seguro para UI; nunca incluye cuerpos crudos ni credenciales. */
fun ApiCallResult.Failure.mensajeLectura(contexto: String): String = when (kind) {
    ApiFailureKind.BUSINESS -> data?.message?.takeIf { it.isNotBlank() } ?: "No se pudo $contexto."
    ApiFailureKind.IO -> "No se pudo conectar con VamosPues."
    ApiFailureKind.ACCESS_UNAVAILABLE -> "El acceso a VamosPues no está disponible."
    ApiFailureKind.INVALID_JSON -> "VamosPues devolvió datos incompletos o inválidos."
    ApiFailureKind.GATEWAY, ApiFailureKind.ORIGIN_REJECTED -> "No se pudo $contexto en VamosPues."
}

/**
 * Para la adaptación final de A: lecturas de lista/objeto -> `Resultado`.
 * `contexto` completa la frase "No se pudo …", por ejemplo "cargar los lobbies".
 */
fun <T> ApiCallResult<T>.aResultadoLectura(contexto: String): Resultado<T> = when (this) {
    is ApiCallResult.Failure -> Resultado.Error(mensajeLectura(contexto))
    is ApiCallResult.Success -> data.payload?.let { Resultado.Exito(it) }
        ?: Resultado.Error("VamosPues devolvió datos incompletos o inválidos.")
}

/**
 * Para la adaptación final de A: `get-lobby` -> `Resultado<DetalleLobbyRemoto?>`.
 * Solo el 404 de negocio `LOBBY_NOT_FOUND` es ausencia (`Exito(null)`); `USER_NOT_FOUND`,
 * un 404 del gateway sin envelope, 403 o errores de red siguen siendo `Resultado.Error`.
 */
fun ApiCallResult<DetalleLobbyRemoto>.aResultadoDetalle(): Resultado<DetalleLobbyRemoto?> =
    if (esLobbyNoEncontrado()) Resultado.Exito(null) else aResultadoLectura("cargar el lobby")
