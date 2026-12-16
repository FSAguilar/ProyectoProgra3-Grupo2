package com.upb.vamospues.data.remote.vamospues.participaciones

import com.upb.vamospues.data.mappers.codigoAEstadoParticipacion
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.ApiData
import com.upb.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.upb.vamospues.model.ParticipanteVisible
import java.time.DateTimeException
import java.time.Instant

internal fun ParticipacionDto.aParticipanteVisible(): ParticipanteVisible =
    ParticipanteVisible(
        lobbyId = requireNotNull(lobbyId),
        usuarioId = requireNotNull(usuarioId),
        fechaUnion = Instant.parse(requireNotNull(fechaUnion)),
        estado = codigoAEstadoParticipacion(requireNotNull(estado)),
        checkInRealizado = checkInRealizado.aBooleano(),
    )

internal fun ParticipacionDetalleDto.aParticipanteVisible(): ParticipanteVisible =
    ParticipanteVisible(
        lobbyId = requireNotNull(lobbyId),
        usuarioId = requireNotNull(usuarioId),
        fechaUnion = Instant.parse(requireNotNull(fechaUnion)),
        estado = codigoAEstadoParticipacion(requireNotNull(estado)),
        checkInRealizado = checkInRealizado.aBooleano(),
        nombre = requireNotNull(nombre),
        karma = reputacionKarma,
    )

private fun Int?.aBooleano(): Boolean = when (this) {
    0 -> false
    1 -> true
    else -> throw IllegalArgumentException("checkInRealizado debe ser 0 o 1")
}

internal fun <D, T> ApiCallResult<D>.mapearParticipacion(
    codigoEsperado: String,
    transformar: (D) -> T,
): ApiCallResult<T> = when (this) {
    is ApiCallResult.Failure -> this
    is ApiCallResult.Success -> {
        val payload = data.payload
        if (httpStatus !in setOf(200, 201) || data.code != codigoEsperado || payload == null) {
            ApiCallResult.Failure(ApiFailureKind.INVALID_JSON, httpStatus, metadata = metadata)
        } else {
            try {
                ApiCallResult.Success(
                    httpStatus,
                    ApiData(true, data.code, data.message, transformar(payload)),
                    metadata,
                )
            } catch (_: IllegalArgumentException) {
                ApiCallResult.Failure(ApiFailureKind.INVALID_JSON, httpStatus, metadata = metadata)
            } catch (_: DateTimeException) {
                ApiCallResult.Failure(ApiFailureKind.INVALID_JSON, httpStatus, metadata = metadata)
            }
        }
    }
}

internal fun ApiCallResult<List<ParticipacionDetalleDto?>>.mapearListaParticipaciones(): ApiCallResult<List<ParticipanteVisible>> =
    mapearParticipacion("OK") { lista -> lista.map { requireNotNull(it).aParticipanteVisible() } }
