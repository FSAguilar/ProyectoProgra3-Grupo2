package com.example.vamospues.data.remote.vamospues.participaciones

import com.example.vamospues.data.lobbies.ParticipacionComandos
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.ApiData
import com.example.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.example.vamospues.model.ParticipanteVisible

class ParticipacionComandosRemotos(
    private val remote: ParticipacionesRemoteDataSource,
) : ParticipacionComandos {
    override suspend fun listarParticipaciones(lobbyId: String, usuarioId: String): ApiCallResult<List<ParticipanteVisible>> =
        remote.listar(lobbyId, usuarioId).mapearListaParticipaciones()

    override suspend fun participar(
        lobbyId: String,
        usuarioId: String,
        codigoInvitacion: String?,
    ): ApiCallResult<ParticipanteVisible> =
        remote.crear(CrearParticipacionDto(lobbyId, usuarioId, codigoInvitacion))
            .mapearParticipacionCodigo("CREATED", "UPDATED")

    override suspend fun cancelarParticipacion(lobbyId: String, usuarioId: String): ApiCallResult<ParticipanteVisible> =
        remote.cancelar(lobbyId, usuarioId).mapearParticipacionCodigo("UPDATED")

    override suspend fun resolverSolicitud(
        lobbyId: String,
        usuarioId: String,
        participanteId: String,
        aprobar: Boolean,
    ): ApiCallResult<ParticipanteVisible> =
        remote.resolver(lobbyId, usuarioId, participanteId, aprobar)
            .mapearParticipacionCodigo("UPDATED")

    override suspend fun eliminarParticipacion(lobbyId: String, usuarioId: String): ApiCallResult<ParticipanteVisible> =
        remote.eliminar(lobbyId, usuarioId).mapearParticipacionCodigo("DELETED")
}

private fun ApiCallResult<ParticipacionDto>.mapearParticipacionCodigo(
    vararg codigos: String,
): ApiCallResult<ParticipanteVisible> =
    when (this) {
        is ApiCallResult.Failure -> this
        is ApiCallResult.Success -> {
            if (data.code !in codigos || data.payload == null || httpStatus !in setOf(200, 201)) {
                ApiCallResult.Failure(ApiFailureKind.INVALID_JSON, httpStatus, metadata = metadata)
            } else {
                try {
                    ApiCallResult.Success(
                        httpStatus,
                        ApiData(true, data.code, data.message, data.payload.aParticipanteVisible()),
                        metadata,
                    )
                } catch (_: IllegalArgumentException) {
                    ApiCallResult.Failure(ApiFailureKind.INVALID_JSON, httpStatus, metadata = metadata)
                } catch (_: java.time.DateTimeException) {
                    ApiCallResult.Failure(ApiFailureKind.INVALID_JSON, httpStatus, metadata = metadata)
                }
            }
        }
    }
