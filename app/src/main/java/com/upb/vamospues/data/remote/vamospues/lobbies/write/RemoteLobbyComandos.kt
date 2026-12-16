package com.upb.vamospues.data.remote.vamospues.lobbies.write

import com.upb.vamospues.data.lobbies.LobbyComandos
import com.upb.vamospues.data.lobbies.SolicitudCrearLobby
import com.upb.vamospues.data.mappers.codigoAEstadoLobby
import com.upb.vamospues.data.mappers.codigoANivelHabilidad
import com.upb.vamospues.data.mappers.codigoATipoAcceso
import com.upb.vamospues.data.mappers.codigoAVisibilidad
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.validarYMapear
import com.upb.vamospues.model.UsuarioAutenticado

class RemoteLobbyComandos(
    private val dataSource: LobbiesWriteRemoteDataSource,
) : LobbyComandos {

    override suspend fun crearLobby(
        organizadorId: String,
        solicitud: SolicitudCrearLobby,
    ): ApiCallResult<String> = crearLobbyAutenticado(organizadorId, solicitud, null)

    suspend fun crearLobbyAutenticado(
        organizadorId: String,
        solicitud: SolicitudCrearLobby,
        identidad: UsuarioAutenticado?,
    ): ApiCallResult<String> = dataSource.crearLobby(solicitud.aCrearDto(), identidad)
        .validarYMapear(201, "CREATED") { creado ->
            requireNotNull(creado.id).also { require(it.isNotBlank()) }
        }

    override suspend fun actualizarLobby(
        lobbyId: String,
        usuarioId: String,
        solicitud: SolicitudCrearLobby,
    ): ApiCallResult<Unit> = actualizarLobbyAutenticado(lobbyId, usuarioId, solicitud, null)

    suspend fun actualizarLobbyAutenticado(
        lobbyId: String,
        usuarioId: String,
        solicitud: SolicitudCrearLobby,
        identidad: UsuarioAutenticado?,
    ): ApiCallResult<Unit> = dataSource.actualizarLobby(lobbyId, solicitud.aActualizarDto(), identidad)
        .validarYMapear(200, "UPDATED") { actualizado ->
            require(actualizado.id == lobbyId && lobbyId.isNotBlank())
            requireNotNull(actualizado.titulo)
            requireNotNull(actualizado.descripcion)
            require(requireNotNull(actualizado.cupoMaximo) > 0)
            codigoATipoAcceso(requireNotNull(actualizado.tipoAcceso))
            codigoAVisibilidad(requireNotNull(actualizado.visibilidad))
            codigoANivelHabilidad(requireNotNull(actualizado.nivel))
            codigoAEstadoLobby(requireNotNull(actualizado.estado))
            Unit
        }

    suspend fun cancelarLobby(id: String, identidad: UsuarioAutenticado?): ApiCallResult<Unit> =
        dataSource.cancelarLobby(id, identidad).validarYMapear(200, "UPDATED") {
            require(it.id == id && !it.canceladoEn.isNullOrBlank())
            Unit
        }

    override suspend fun eliminarLobby(
        lobbyId: String,
        usuarioId: String,
    ): ApiCallResult<Unit> = eliminarLobbyAutenticado(lobbyId, usuarioId, null)

    suspend fun eliminarLobbyAutenticado(
        lobbyId: String,
        usuarioId: String,
        identidad: UsuarioAutenticado?,
    ): ApiCallResult<Unit> = dataSource.eliminarLobby(lobbyId, identidad)
        .validarYMapear(200, "DELETED") { eliminado ->
            require(eliminado.id == lobbyId && lobbyId.isNotBlank())
            requireNotNull(eliminado.titulo)
            Unit
        }
}
