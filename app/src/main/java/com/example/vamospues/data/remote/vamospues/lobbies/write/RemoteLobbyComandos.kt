package com.example.vamospues.data.remote.vamospues.lobbies.write

import com.example.vamospues.data.lobbies.LobbyComandos
import com.example.vamospues.data.lobbies.SolicitudCrearLobby
import com.example.vamospues.data.mappers.codigoAEstadoLobby
import com.example.vamospues.data.mappers.codigoANivelHabilidad
import com.example.vamospues.data.mappers.codigoATipoAcceso
import com.example.vamospues.data.mappers.codigoAVisibilidad
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.validarYMapear

class RemoteLobbyComandos(
    private val dataSource: LobbiesWriteRemoteDataSource,
) : LobbyComandos {

    override suspend fun crearLobby(
        organizadorId: String,
        solicitud: SolicitudCrearLobby,
    ): ApiCallResult<String> = dataSource.crearLobby(solicitud.aCrearDto(organizadorId))
        .validarYMapear(201, "CREATED") { creado ->
            requireNotNull(creado.id).also { require(it.isNotBlank()) }
        }

    override suspend fun actualizarLobby(
        lobbyId: String,
        usuarioId: String,
        solicitud: SolicitudCrearLobby,
    ): ApiCallResult<Unit> = dataSource.actualizarLobby(lobbyId, usuarioId, solicitud.aActualizarDto())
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

    override suspend fun eliminarLobby(
        lobbyId: String,
        usuarioId: String,
    ): ApiCallResult<Unit> = dataSource.eliminarLobby(lobbyId, usuarioId)
        .validarYMapear(200, "DELETED") { eliminado ->
            require(eliminado.id == lobbyId && lobbyId.isNotBlank())
            requireNotNull(eliminado.titulo)
            Unit
        }
}
