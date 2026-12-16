package com.upb.vamospues.ui.screens.detalle

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.upb.vamospues.data.VamosPuesDependencias
import com.upb.vamospues.data.lobbies.IdentidadLocal
import com.upb.vamospues.data.lobbies.LobbiesRepository
import com.upb.vamospues.data.mappers.CodigosEstado
import com.upb.vamospues.model.DetalleLobbyRemoto
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.EstadoParticipacion
import com.upb.vamospues.model.estado.EstadoLobby
import com.upb.vamospues.util.Resultado
import java.time.Clock
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch

sealed interface EventoDetalle {
    data class Participacion(val evento: EventoParticipacion) : EventoDetalle
    data class NavegarCheckIn(val lobbyId: String) : EventoDetalle
    data class Mensaje(val texto: String) : EventoDetalle
    data class NoDisponible(val texto: String) : EventoDetalle
    data class LobbyActualizado(val eliminado: Boolean, val mensaje: String) : EventoDetalle
}

@OptIn(ExperimentalCoroutinesApi::class)
class DetalleViewModel(
    private val repository: LobbiesRepository,
    private val identidadLocal: IdentidadLocal,
    private val clock: Clock = Clock.system(ZoneId.of(CodigosEstado.ZONA_BOLIVIA)),
) : ViewModel() {

    private val lobbyIdActual = MutableStateFlow<String?>(null)
    private val recargaTrigger = MutableStateFlow(0)
    private var operacionParticipacion: Job? = null
    private val estadoOperacion = MutableStateFlow(false)
    val operando: StateFlow<Boolean> = estadoOperacion

    private val _eventos = MutableSharedFlow<EventoDetalle>(extraBufferCapacity = 8)
    val eventos: SharedFlow<EventoDetalle> = _eventos.asSharedFlow()

    val uiState: StateFlow<DetalleUiState> = combine(lobbyIdActual, recargaTrigger) { id, _ -> id }
        .flatMapLatest { lobbyId ->
            if (lobbyId.isNullOrBlank()) {
                flowOf(DetalleUiState.Error(noEncontrado = true))
            } else {
                combine(
                    observarLobby(lobbyId),
                    identidadLocal.observarUsuarioActual(),
                ) { resultadoLobby, usuario ->
                    when (resultadoLobby) {
                        is Resultado.Error -> DetalleUiState.Error(
                            noEncontrado = false,
                            mensaje = resultadoLobby.mensaje,
                        )
                        is Resultado.Exito -> {
                            val lobby = resultadoLobby.datos
                            if (lobby == null || usuario == null) {
                                DetalleUiState.Error(noEncontrado = true)
                            } else if (lobby.resumen.usuarioIdConsulta != usuario.id) {
                                DetalleUiState.Cargando
                            } else if (lobby.resumen.participantesConfirmados == null) {
                                DetalleUiState.Error(mensaje = "El conteo de cupos no está disponible.")
                            } else {
                                val resumen = lobby.resumen
                                val ahora = LocalDateTime.now(resumen.zona?.let(clock::withZone) ?: clock)
                                val hoy = ahora.toLocalDate()
                                val accion = accionPorDefecto(lobby, usuario.id)
                                val motivo = validarElegibilidadAccion(lobby, usuario.id, usuario.estado == EstadoCuenta.ACTIVA, hoy) ?: when {
                                    accion in setOf(AccionDetalle.UNIRME, AccionDetalle.SOLICITAR) &&
                                        resumen.fechaHora.isBefore(ahora) -> "La hora del lobby ya pasó."
                                    else -> null
                                }
                                DetalleUiState.Contenido(
                                    lobby = detalleLobbyUi(lobby, usuario.nombre, hoy),
                                    accion = accion,
                                    checkInDisponibleHoy = resumen.fechaHora.toLocalDate() == hoy,
                                    accionPermitida = motivo == null,
                                    motivoRestriccion = motivo,
                                    lobbyPersistido = lobby,
                                    usuarioActualId = usuario.id,
                                )
                            }
                        }
                    }
                }.onStart { emit(DetalleUiState.Cargando) }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(replayExpirationMillis = 0),
            initialValue = DetalleUiState.Cargando,
        )

    fun observarLobby(lobbyId: String): Flow<Resultado<DetalleLobbyRemoto?>> =
        repository.observarLobby(lobbyId)

    fun cargar(lobbyId: String) {
        if (lobbyIdActual.value != lobbyId) operacionParticipacion?.cancel()
        lobbyIdActual.value = lobbyId
    }

    fun reintentar() {
        recargaTrigger.value += 1
    }

    fun ejecutarAccionPrincipal(codigoInvitacion: String? = null) {
        val estado = uiState.value as? DetalleUiState.Contenido ?: return
        val lobbyId = estado.lobby.id
        if (!estado.accionPermitida) {
            estado.motivoRestriccion?.let { _eventos.tryEmit(EventoDetalle.Mensaje(it)) }
            return
        }
        when (estado.accion) {
            AccionDetalle.UNIRME -> unirse(codigoInvitacion)
            AccionDetalle.SOLICITAR -> solicitar(codigoInvitacion)
            AccionDetalle.CHECK_IN -> {
                if (estado.checkInDisponibleHoy) {
                    _eventos.tryEmit(EventoDetalle.NavegarCheckIn(lobbyId))
                } else {
                    _eventos.tryEmit(
                        EventoDetalle.Mensaje("El check-in solo está disponible el día del evento."),
                    )
                }
            }
            else -> Unit
        }
    }

    fun unirse(codigoInvitacion: String? = null) =
        ejecutarParticipacion { repository.participar(it, codigoInvitacion) }

    fun solicitar(codigoInvitacion: String? = null) = unirse(codigoInvitacion)

    fun cancelarParticipacion() = ejecutarParticipacion(repository::cancelarParticipacion)

    fun aprobarSolicitud(participanteId: String) = resolverSolicitud(participanteId, aprobar = true)

    fun rechazarSolicitud(participanteId: String) = resolverSolicitud(participanteId, aprobar = false)

    fun resolverSolicitud(participanteId: String, aprobar: Boolean) =
        ejecutarParticipacion { repository.resolverSolicitud(it, participanteId, aprobar) }

    private fun ejecutarParticipacion(accion: suspend (String) -> Resultado<EstadoParticipacion>) {
        val lobbyId = lobbyIdActual.value ?: return
        val contenido = uiState.value as? DetalleUiState.Contenido ?: return
        if (contenido.lobby.id != lobbyId) return
        if (operacionParticipacion?.isActive == true) return
        estadoOperacion.value = true
        operacionParticipacion = viewModelScope.launch {
            val actor = identidadLocal.obtenerUsuarioActual() ?: return@launch
            if (actor.id != contenido.usuarioActualId) return@launch
            val resultado = accion(lobbyId)
            if (lobbyIdActual.value == lobbyId && identidadLocal.obtenerUsuarioActual()?.id == actor.id) {
                emitirResultadoParticipacion(lobbyId, resultado)
            }
        }.also { it.invokeOnCompletion { estadoOperacion.value = false } }
    }

    suspend fun revisarLobbyAutorizado(aprobar: Boolean): Resultado<EstadoLobby> {
        val lobbyId = lobbyIdActual.value
            ?: return Resultado.Error("No hay un lobby seleccionado.")
        return repository.revisarLobby(lobbyId, aprobar)
    }

    fun cancelarLobby() = gestionarLobby(false, "Lobby cancelado", repository::cancelarLobby)

    fun eliminarLobby() = gestionarLobby(true, "Lobby eliminado", repository::eliminarLobby)

    fun editarLobby(titulo: String, descripcion: String) {
        val detalle = (uiState.value as? DetalleUiState.Contenido)?.lobbyPersistido ?: return
        val resumen = detalle.resumen
        val solicitud = com.upb.vamospues.data.lobbies.SolicitudCrearLobby(
            titulo.trim(), descripcion.trim(), resumen.fechaHora, resumen.zona ?: return,
            resumen.cupoMaximo, resumen.tipoAcceso ?: return, resumen.visibilidad ?: return,
            resumen.categoriaId ?: return,
            com.upb.vamospues.model.Ubicacion(resumen.latitud ?: return, resumen.longitud ?: return,
                resumen.nombreLugar ?: return, detalle.direccion.orEmpty(), detalle.referencia.orEmpty()),
            resumen.nivel ?: return,
        )
        gestionarLobby(false, "Cambios guardados") { repository.actualizarLobby(it, solicitud) }
    }

    private fun gestionarLobby(eliminado: Boolean, mensaje: String, operacion: suspend (String) -> Resultado<Unit>) {
        val detalle = uiState.value as? DetalleUiState.Contenido ?: return
        val id = lobbyIdActual.value ?: return
        if (detalle.lobby.id != id || detalle.lobbyPersistido?.resumen?.esOrganizador != true ||
            operacionParticipacion?.isActive == true) return
        estadoOperacion.value = true
        operacionParticipacion = viewModelScope.launch {
            val actor = identidadLocal.obtenerUsuarioActual() ?: return@launch
            if (actor.id != detalle.usuarioActualId) return@launch
            val resultado = operacion(id)
            if (lobbyIdActual.value != id || identidadLocal.obtenerUsuarioActual() !== actor) return@launch
            _eventos.emit(when (resultado) {
                is Resultado.Exito -> EventoDetalle.LobbyActualizado(eliminado, mensaje)
                is Resultado.Error -> EventoDetalle.Mensaje(resultado.mensaje)
            })
        }.also { it.invokeOnCompletion { estadoOperacion.value = false } }
    }

    fun comoLlegar() {
        _eventos.tryEmit(
            EventoDetalle.NoDisponible("La navegación en mapa aún no está disponible."),
        )
    }

    private fun emitirResultadoParticipacion(
        lobbyId: String,
        resultado: Resultado<EstadoParticipacion>,
    ) {
        when (resultado) {
            is Resultado.Exito -> _eventos.tryEmit(
                EventoDetalle.Participacion(EventoParticipacion.Actualizada(lobbyId, resultado.datos)),
            )
            is Resultado.Error -> _eventos.tryEmit(
                EventoDetalle.Participacion(EventoParticipacion.Fallida(lobbyId, resultado.mensaje)),
            )
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val dependencias = VamosPuesDependencias.obtener(context)
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return DetalleViewModel(
                        repository = dependencias.lobbyRepository,
                        identidadLocal = dependencias.identidadLocal,
                    ) as T
                }
            }
        }
    }
}
