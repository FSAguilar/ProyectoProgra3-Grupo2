package com.example.vamospues.data.remote.vamospues.common

import java.time.DateTimeException

internal fun <D, T> ApiCallResult<D>.validarYMapear(
    estadoHttp: Int,
    codigo: String,
    transformar: (D) -> T,
): ApiCallResult<T> = when (this) {
    is ApiCallResult.Failure -> this
    is ApiCallResult.Success -> {
        val payload = data.payload
        val invalido = ApiCallResult.Failure(ApiFailureKind.INVALID_JSON, httpStatus, metadata = metadata)
        if (httpStatus != estadoHttp || data.code != codigo || !data.success || payload == null) {
            invalido
        } else {
            try {
                ApiCallResult.Success(
                    httpStatus,
                    ApiData(true, data.code, data.message, transformar(payload)),
                    metadata,
                )
            } catch (_: IllegalArgumentException) {
                invalido
            } catch (_: DateTimeException) {
                invalido
            }
        }
    }
}
