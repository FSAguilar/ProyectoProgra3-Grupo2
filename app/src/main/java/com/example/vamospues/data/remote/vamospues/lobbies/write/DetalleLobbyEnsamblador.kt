package com.example.vamospues.data.remote.vamospues.lobbies.write

import com.example.vamospues.data.lobbies.LobbyLecturas
import com.example.vamospues.data.lobbies.ParticipacionComandos
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.ApiData
import com.example.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.example.vamospues.data.remote.vamospues.usuarios.UsuariosRemoteDataSource
import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.ParticipanteVisible

class DetalleLobbyEnsamblador(
    private val lobbyLecturas: LobbyLecturas,
    private val participacionComandos: ParticipacionComandos,
    private val usuariosRemoteDataSource: UsuariosRemoteDataSource? = null,
) {
    suspend fun ensamblarDetalle(
        lobbyId: String,
        usuarioId: String,
    ): ApiCallResult<DetalleLobbyRemoto> {
        val resultadoLobby = lobbyLecturas.obtenerLobby(lobbyId, usuarioId)
        if (resultadoLobby !is ApiCallResult.Success) {
            return resultadoLobby
        }

        val baseDetalle = resultadoLobby.data.payload
            ?: return ApiCallResult.Failure(
                kind = ApiFailureKind.INVALID_JSON,
                httpStatus = resultadoLobby.httpStatus,
            )

        var resumen = baseDetalle.resumen

        val catId = resumen.categoriaId
        if (resumen.categoria == null && !catId.isNullOrBlank()) {
            val resultadoCat = lobbyLecturas.obtenerCategoria(catId)
            if (resultadoCat is ApiCallResult.Success) {
                resumen = resumen.copy(
                    categoria = resultadoCat.data.payload?.nombre,
                    requiereVerificacionEdad = resultadoCat.data.payload?.requiereVerificacionEdad,
                )
            }
        }

        val orgId = resumen.organizadorId
        if (resumen.organizador == null && !orgId.isNullOrBlank() && usuariosRemoteDataSource != null) {
            val resultadoUsuario = usuariosRemoteDataSource.obtener(orgId)
            if (resultadoUsuario is ApiCallResult.Success) {
                resumen = resumen.copy(organizador = resultadoUsuario.data.payload?.nombre)
            }
        }

        val participantes: List<ParticipanteVisible>? = when (
            val resultadoPart = participacionComandos.listarParticipaciones(lobbyId, usuarioId)
        ) {
            is ApiCallResult.Success -> resultadoPart.data.payload
            is ApiCallResult.Failure -> baseDetalle.participantesVisibles
        }

        val detalleEnsamblado = DetalleLobbyRemoto(
            resumen = resumen,
            direccion = baseDetalle.direccion,
            referencia = baseDetalle.referencia,
            participantesVisibles = participantes,
        )

        return ApiCallResult.Success(
            httpStatus = resultadoLobby.httpStatus,
            data = ApiData(
                success = true,
                code = resultadoLobby.data.code,
                message = resultadoLobby.data.message,
                payload = detalleEnsamblado,
            ),
            metadata = resultadoLobby.metadata,
        )
    }
}
