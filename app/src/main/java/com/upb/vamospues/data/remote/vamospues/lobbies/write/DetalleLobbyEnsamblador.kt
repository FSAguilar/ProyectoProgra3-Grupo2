package com.upb.vamospues.data.remote.vamospues.lobbies.write

import com.upb.vamospues.data.lobbies.LobbyLecturas
import com.upb.vamospues.data.lobbies.ParticipacionComandos
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.ApiData
import com.upb.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.upb.vamospues.data.remote.vamospues.usuarios.UsuariosRemoteDataSource
import com.upb.vamospues.model.DetalleLobbyRemoto
import com.upb.vamospues.model.UsuarioAutenticado

class DetalleLobbyEnsamblador(
    private val lobbyLecturas: LobbyLecturas,
    private val participacionComandos: ParticipacionComandos,
    private val usuariosRemoteDataSource: UsuariosRemoteDataSource? = null,
) {
    suspend fun ensamblarDetalle(
        lobbyId: String,
        usuarioId: String,
        identidad: UsuarioAutenticado? = null,
    ): ApiCallResult<DetalleLobbyRemoto> {
        val resultadoLobby = (lobbyLecturas as? com.upb.vamospues.data.remote.vamospues.lobbies.read.LobbyLecturasRemotas)
            ?.obtenerLobby(lobbyId, usuarioId, identidad)
            ?: lobbyLecturas.obtenerLobby(lobbyId, usuarioId)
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
            val resultadoCat = (lobbyLecturas as? com.upb.vamospues.data.remote.vamospues.lobbies.read.LobbyLecturasRemotas)
                ?.obtenerCategoria(catId, identidad)
                ?: lobbyLecturas.obtenerCategoria(catId)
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

        val participantes = when (
            val resultadoPart = (participacionComandos as? com.upb.vamospues.data.remote.vamospues.participaciones.ParticipacionComandosRemotos)
                ?.listarParticipacionesAutenticado(lobbyId, usuarioId, identidad)
                ?: participacionComandos.listarParticipaciones(lobbyId, usuarioId)
        ) {
            is ApiCallResult.Success -> resultadoPart.data.payload
            is ApiCallResult.Failure -> null
        }

        val detalleEnsamblado = baseDetalle.copy(
            resumen = resumen,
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
