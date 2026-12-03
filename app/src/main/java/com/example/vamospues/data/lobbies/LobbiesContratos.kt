package com.example.vamospues.data.lobbies

import com.example.vamospues.data.local.lobby.CodigosEstado
import com.example.vamospues.data.local.lobby.UsuarioDao
import com.example.vamospues.data.local.lobby.aDominio
import com.example.vamospues.model.Administrador
import com.example.vamospues.model.Categoria
import com.example.vamospues.model.Lobby
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.model.Usuario
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.util.Resultado
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

data class SolicitudCrearLobby(
    val titulo: String,
    val descripcion: String,
    val fechaHora: LocalDateTime,
    val zona: ZoneId = ZoneId.of(CodigosEstado.ZONA_BOLIVIA),
    val cupoMaximo: Int,
    val tipoAcceso: TipoAcceso,
    val visibilidad: Visibilidad,
    val categoriaId: String,
    val ubicacion: Ubicacion,
    val nivel: NivelHabilidad,
)

interface IdentidadLocal {
    fun observarUsuarioActual(): Flow<Usuario?>
    suspend fun obtenerUsuarioActual(): Usuario?
}

interface AutoridadModeracionLocal {
    fun puedeRevisar(usuario: Usuario): Boolean
}

class AutoridadModeracionPorRol(
    private val idsRevisoresAutorizados: Set<String> = setOf("admin"),
) : AutoridadModeracionLocal {
    override fun puedeRevisar(usuario: Usuario): Boolean =
        usuario is Administrador || usuario.id in idsRevisoresAutorizados
}

/**
 * Identidad local de prueba: guarda únicamente el ID seleccionado y resuelve la entidad
 * correspondiente desde `usuarios` en Room; emite `null` cuando no hay selección o falta en BD.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class IdentidadLocalDao(
    private val usuarioDao: UsuarioDao,
    usuarioInicialId: String? = null,
) : IdentidadLocal {
    private val usuarioIdSeleccionado = MutableStateFlow(usuarioInicialId)

    fun seleccionarUsuario(usuarioId: String?) {
        usuarioIdSeleccionado.value = usuarioId
    }

    override fun observarUsuarioActual(): Flow<Usuario?> =
        usuarioIdSeleccionado.flatMapLatest { id ->
            if (id.isNullOrBlank()) {
                flowOf(null)
            } else {
                usuarioDao.observarPorId(id).map { entity -> entity?.aDominio() }
            }
        }

    override suspend fun obtenerUsuarioActual(): Usuario? {
        val id = usuarioIdSeleccionado.value ?: return null
        if (id.isBlank()) return null
        return usuarioDao.obtenerPorId(id)?.aDominio()
    }
}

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

sealed interface EventoParticipacion {
    data class Actualizada(val lobbyId: String, val estado: EstadoParticipacion) : EventoParticipacion
    data class Fallida(val lobbyId: String, val mensaje: String) : EventoParticipacion
}
