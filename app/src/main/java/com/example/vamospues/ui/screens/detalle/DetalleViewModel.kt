package com.example.vamospues.ui.screens.detalle

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.vamospues.data.LobbyRepository
import com.example.vamospues.data.VamosPuesDependencias
import com.example.vamospues.data.lobbies.EventoParticipacion
import com.example.vamospues.data.lobbies.IdentidadLocal
import com.example.vamospues.data.lobbies.LobbiesRepository
import com.example.vamospues.data.local.lobby.CodigosEstado
import com.example.vamospues.model.Lobby
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.model.estado.EstadoLobby
import com.example.vamospues.util.Resultado
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import kotlinx.coroutines.launch

sealed interface EventoDetalle {
    data class Participacion(val evento: EventoParticipacion) : EventoDetalle
    data class NavegarCheckIn(val lobbyId: String) : EventoDetalle
    data class Mensaje(val texto: String) : EventoDetalle
    data class NoDisponible(val texto: String) : EventoDetalle
}

@OptIn(ExperimentalCoroutinesApi::class)
class DetalleViewModel(
    private val repository: LobbiesRepository,
    private val identidadLocal: IdentidadLocal,
    private val clock: Clock = Clock.system(ZoneId.of(CodigosEstado.ZONA_BOLIVIA)),
) : ViewModel() {

    private val lobbyIdActual = MutableStateFlow<String?>(null)
    private val recargaTrigger = MutableStateFlow(0)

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
                            } else {
                                val hoy = LocalDate.now(clock)
                                val accion = accionPorDefecto(lobby, usuario)
                                val motivo = validarElegibilidadAccion(lobby, usuario, hoy)
                                DetalleUiState.Contenido(
                                    lobby = detalleLobbyUi(lobby, usuario, hoy),
                                    accion = accion,
                                    checkInDisponibleHoy = esDiaDelEvento(lobby, hoy),
                                    accionPermitida = motivo == null,
                                    motivoRestriccion = motivo,
                                )
                            }
                        }
                    }
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DetalleUiState.Cargando,
        )

    fun observarLobby(lobbyId: String): Flow<Resultado<Lobby?>> =
        repository.observarLobby(lobbyId)

    fun cargar(lobbyId: String) {
        lobbyIdActual.value = lobbyId
    }

    fun reintentar() {
        recargaTrigger.value += 1
    }

    fun ejecutarAccionPrincipal(codigoInvitacion: String? = null) {
        val estado = uiState.value as? DetalleUiState.Contenido ?: return
        val lobbyId = estado.lobby.id
        if (!estado.accionPermitida && estado.motivoRestriccion != null) {
            _eventos.tryEmit(EventoDetalle.Mensaje(estado.motivoRestriccion))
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

    fun unirse(codigoInvitacion: String? = null) {
        val lobbyId = lobbyIdActual.value ?: return
        viewModelScope.launch {
            val resultado = repository.participar(lobbyId, codigoInvitacion)
            emitirResultadoParticipacion(lobbyId, resultado)
        }
    }

    fun solicitar(codigoInvitacion: String? = null) {
        val lobbyId = lobbyIdActual.value ?: return
        viewModelScope.launch {
            val resultado = repository.participar(lobbyId, codigoInvitacion)
            emitirResultadoParticipacion(lobbyId, resultado)
        }
    }

    fun cancelarParticipacion() {
        val lobbyId = lobbyIdActual.value ?: return
        viewModelScope.launch {
            val resultado = repository.cancelarParticipacion(lobbyId)
            emitirResultadoParticipacion(lobbyId, resultado)
        }
    }

    fun aprobarSolicitud(participanteId: String) = resolverSolicitud(participanteId, aprobar = true)

    fun rechazarSolicitud(participanteId: String) = resolverSolicitud(participanteId, aprobar = false)

    fun resolverSolicitud(participanteId: String, aprobar: Boolean) {
        val lobbyId = lobbyIdActual.value ?: return
        viewModelScope.launch {
            when (val resultado = repository.resolverSolicitud(lobbyId, participanteId, aprobar)) {
                is Resultado.Exito -> _eventos.tryEmit(
                    EventoDetalle.Participacion(EventoParticipacion.Actualizada(lobbyId, resultado.datos)),
                )
                is Resultado.Error -> _eventos.tryEmit(
                    EventoDetalle.Participacion(EventoParticipacion.Fallida(lobbyId, resultado.mensaje)),
                )
            }
        }
    }

    suspend fun revisarLobbyAutorizado(aprobar: Boolean): Resultado<EstadoLobby> {
        val lobbyId = lobbyIdActual.value
            ?: return Resultado.Error("No hay un lobby seleccionado.")
        val repo = repository as? LobbyRepository
            ?: return Resultado.Error("La revisión local requiere LobbyRepository.")
        return repo.revisarLobby(lobbyId, aprobar)
    }

    fun reportar() {
        _eventos.tryEmit(
            EventoDetalle.NoDisponible("El envío remoto de reportes aún no está disponible."),
        )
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
