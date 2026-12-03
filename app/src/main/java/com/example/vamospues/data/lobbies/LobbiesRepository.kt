package com.example.vamospues.data.lobbies

import com.example.vamospues.model.Categoria
import com.example.vamospues.model.Lobby
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.flow.Flow

interface LobbiesRepository {
    fun observarCategorias(): Flow<Resultado<List<Categoria>>>
    fun observarPublicosActivos(): Flow<Resultado<List<Lobby>>>
    fun observarMisLobbies(): Flow<Resultado<List<Lobby>>>
    fun observarLobby(lobbyId: String): Flow<Resultado<Lobby?>>
    suspend fun obtenerLobby(lobbyId: String): Resultado<Lobby?>
    suspend fun crearLobby(solicitud: SolicitudCrearLobby): Resultado<String>
    suspend fun participar(lobbyId: String, codigoInvitacion: String? = null): Resultado<EstadoParticipacion>
    suspend fun cancelarParticipacion(lobbyId: String): Resultado<EstadoParticipacion>
    suspend fun resolverSolicitud(
        lobbyId: String,
        participanteId: String,
        aprobar: Boolean,
    ): Resultado<EstadoParticipacion>
}
