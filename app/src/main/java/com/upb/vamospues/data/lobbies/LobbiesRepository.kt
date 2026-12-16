package com.upb.vamospues.data.lobbies

import com.upb.vamospues.model.Categoria
import com.upb.vamospues.model.enums.EstadoParticipacion
import com.upb.vamospues.model.estado.EstadoLobby
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.flow.Flow

data class PublicacionPendiente(
    val id: String,
    val titulo: String,
    val descripcion: String,
    val organizador: String? = null,
    val categoria: String? = null,
    val fechaHora: java.time.LocalDateTime? = null,
)

interface LobbiesRepository : RemoteLobbiesReadContract {
    fun observarCategorias(): Flow<Resultado<List<Categoria>>>
    suspend fun crearLobby(solicitud: SolicitudCrearLobby): Resultado<String>
    fun observarPendientesRevision(): Flow<Resultado<List<PublicacionPendiente>>>
    suspend fun revisarLobby(lobbyId: String, aprobar: Boolean): Resultado<EstadoLobby>
    suspend fun revisarLobby(lobbyId: String, aprobar: Boolean, motivo: String?): Resultado<EstadoLobby> =
        revisarLobby(lobbyId, aprobar)
    suspend fun cancelarLobby(lobbyId: String): Resultado<Unit> = Resultado.Error("Cancelación no disponible.")
    suspend fun actualizarLobby(lobbyId: String, solicitud: SolicitudCrearLobby): Resultado<Unit>
    suspend fun eliminarLobby(lobbyId: String): Resultado<Unit>
    suspend fun participar(lobbyId: String, codigoInvitacion: String? = null): Resultado<EstadoParticipacion>
    suspend fun cancelarParticipacion(lobbyId: String): Resultado<EstadoParticipacion>
    suspend fun resolverSolicitud(
        lobbyId: String,
        participanteId: String,
        aprobar: Boolean,
    ): Resultado<EstadoParticipacion>
}
