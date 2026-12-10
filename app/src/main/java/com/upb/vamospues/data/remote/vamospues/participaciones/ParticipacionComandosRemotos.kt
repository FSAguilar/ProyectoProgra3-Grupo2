package com.upb.vamospues.data.remote.vamospues.participaciones

import com.upb.vamospues.data.lobbies.ParticipacionComandos
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.ApiData
import com.upb.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.upb.vamospues.model.ParticipanteVisible
import com.upb.vamospues.model.UsuarioAutenticado

class ParticipacionComandosRemotos(
    private val remote: ParticipacionesRemoteDataSource,
) : ParticipacionComandos {
    override suspend fun listarParticipaciones(lobbyId: String, usuarioId: String): ApiCallResult<List<ParticipanteVisible>> =
        listarParticipacionesAutenticado(lobbyId, usuarioId, null)

    suspend fun listarParticipacionesAutenticado(
        lobbyId: String,
        usuarioId: String,
        identidad: UsuarioAutenticado?,
    ): ApiCallResult<List<ParticipanteVisible>> =
        remote.listar(lobbyId, identidad).mapearListaParticipaciones()

    override suspend fun participar(
        lobbyId: String,
        usuarioId: String,
        codigoInvitacion: String?,
    ): ApiCallResult<ParticipanteVisible> =
        participarAutenticado(lobbyId, usuarioId, codigoInvitacion, null)

    suspend fun participarAutenticado(
        lobbyId: String,
        usuarioId: String,
        codigoInvitacion: String?,
        identidad: UsuarioAutenticado?,
    ): ApiCallResult<ParticipanteVisible> =
        remote.crear(lobbyId, codigoInvitacion, identidad)
            .mapearParticipacionCodigo("CREATED", "UPDATED")

    override suspend fun cancelarParticipacion(lobbyId: String, usuarioId: String): ApiCallResult<ParticipanteVisible> =
        cancelarParticipacionAutenticado(lobbyId, usuarioId, null)

    suspend fun cancelarParticipacionAutenticado(
        lobbyId: String,
        usuarioId: String,
        identidad: UsuarioAutenticado?,
    ): ApiCallResult<ParticipanteVisible> =
        remote.eliminar(lobbyId, identidad).mapearParticipacionCodigo("UPDATED", "DELETED")

    override suspend fun resolverSolicitud(
        lobbyId: String,
        usuarioId: String,
        participanteId: String,
        aprobar: Boolean,
    ): ApiCallResult<ParticipanteVisible> =
        resolverSolicitudAutenticado(lobbyId, usuarioId, participanteId, aprobar, null)

    suspend fun resolverSolicitudAutenticado(
        lobbyId: String,
        usuarioId: String,
        participanteId: String,
        aprobar: Boolean,
        identidad: UsuarioAutenticado?,
    ): ApiCallResult<ParticipanteVisible> =
        remote.resolver(lobbyId, participanteId, aprobar, identidad)
            .mapearParticipacionCodigo("UPDATED")

    override suspend fun eliminarParticipacion(lobbyId: String, usuarioId: String): ApiCallResult<ParticipanteVisible> =
        eliminarParticipacionAutenticado(lobbyId, usuarioId, null)

    suspend fun eliminarParticipacionAutenticado(
        lobbyId: String,
        usuarioId: String,
        identidad: UsuarioAutenticado?,
    ): ApiCallResult<ParticipanteVisible> =
        remote.eliminar(lobbyId, identidad).mapearParticipacionCodigo("DELETED")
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
