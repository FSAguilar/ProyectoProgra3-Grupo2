package com.example.vamospues.ui.screens.checkin

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.vamospues.Config
import com.example.vamospues.data.FakeData
import com.example.vamospues.model.enums.EstadoCuenta
import com.example.vamospues.data.QrRepository
import com.example.vamospues.data.VamosPuesDependencias
import com.example.vamospues.data.lobbies.IdentidadLocal
import com.example.vamospues.data.lobbies.LobbiesRepository
import com.example.vamospues.data.mappers.CodigosEstado
import com.example.vamospues.data.mappers.aDetalleLocal
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.util.Resultado
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class EstadoInternoCheckIn(
    val qrState: QrCheckInUiState = QrCheckInUiState.Inactivo,
    val segundosQr: Int = DURACION_QR_DEMO_SEGUNDOS,
    val estadoDemo: CheckInUiState? = null,
    val mensajePendiente: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class CheckInViewModel(
    private val lobbyRepository: LobbiesRepository,
    private val identidadLocal: IdentidadLocal,
    private val qrRepository: QrRepository,
    private val esModoDemo: Boolean = Config.MODO_DEMO,
    private val clock: Clock = Clock.system(ZoneId.of(CodigosEstado.ZONA_BOLIVIA)),
) : ViewModel() {

    private val lobbyIdActual = MutableStateFlow<String?>(null)
    private val recargaTrigger = MutableStateFlow(0)
    private val estadoInterno = MutableStateFlow(EstadoInternoCheckIn())

    private var cicloRenovacion = 0
    private var ultimoLobbyQrId: String? = null
    private var jobQr: Job? = null
    private var jobTemporizador: Job? = null
    private var jobSimulacionDemo: Job? = null

    val uiState: StateFlow<CheckInPantallaState> = combine(lobbyIdActual, recargaTrigger) { id, _ -> id }
        .flatMapLatest { lobbyId ->
            when {
                lobbyId == null -> flowOf(
                    CheckInPantallaState(
                        cargandoLobby = true,
                        esModoDemo = esModoDemo,
                        fechaReferencia = LocalDate.now(clock),
                    ),
                )
                lobbyId.isBlank() -> flowOf(
                    CheckInPantallaState(
                        cargandoLobby = false,
                        errorLobby = "No se encontró el lobby.",
                        esModoDemo = esModoDemo,
                        fechaReferencia = LocalDate.now(clock),
                    ),
                )
                else -> combine(
                    if (esModoDemo) flowOf(Resultado.Exito(FakeData.lobbies.firstOrNull { it.id == lobbyId }?.aDetalleLocal(FakeData.usuarioActual.id)))
                    else lobbyRepository.observarLobby(lobbyId),
                    if (esModoDemo) flowOf(FakeData.usuarioActual) else identidadLocal.observarUsuarioActual(),
                    estadoInterno,
                ) { resultadoLobby, usuario, interno ->
                    val zonaEvento = (resultadoLobby as? Resultado.Exito)?.datos?.resumen?.zona
                    val hoy = LocalDate.now(if (zonaEvento == null) clock else clock.withZone(zonaEvento))
                    when (resultadoLobby) {
                        is Resultado.Error -> CheckInPantallaState(
                            cargandoLobby = false,
                            errorLobby = resultadoLobby.mensaje,
                            esModoDemo = esModoDemo,
                            fechaReferencia = hoy,
                        )
                        is Resultado.Exito -> {
                            val lobby = resultadoLobby.datos
                            if (lobby == null || usuario == null) {
                                CheckInPantallaState(
                                    cargandoLobby = false,
                                    errorLobby = "No se encontró el lobby.",
                                    esModoDemo = esModoDemo,
                                    fechaReferencia = hoy,
                                )
                            } else if (lobby.resumen.usuarioIdConsulta != usuario.id) {
                                CheckInPantallaState(cargandoLobby = true, esModoDemo = esModoDemo, fechaReferencia = hoy)
                            } else {
                                val resumen = lobby.resumen
                                val esOrganizador = resumen.organizadorId == usuario.id
                                val participacion = lobby.participantesVisibles?.firstOrNull { it.usuarioId == usuario.id }
                                val esDiaEvento = resumen.fechaHora.toLocalDate() == hoy
                                val estaConfirmado = esOrganizador ||
                                    participacion?.estado == EstadoParticipacion.CONFIRMADA
                                val accesoPermitido = esModoDemo || (esDiaEvento && estaConfirmado && usuario.estado == EstadoCuenta.ACTIVA)

                                val estadoBase = when {
                                    participacion?.checkInRealizado == true ->
                                        CheckInUiState.ASISTENCIA_CONFIRMADA
                                    esOrganizador -> CheckInUiState.ORGANIZADOR
                                    else -> CheckInUiState.ASISTENTE
                                }
                                val estadoVisual = if (esModoDemo) {
                                    interno.estadoDemo ?: estadoBase
                                } else {
                                    estadoBase
                                }

                                CheckInPantallaState(
                                    cargandoLobby = false,
                                    lobby = CheckInLobbyInfo(
                                        id = resumen.id,
                                        titulo = resumen.titulo,
                                        fechaHora = resumen.fechaHora,
                                        nombreLugar = resumen.nombreLugar ?: "Ubicación no disponible",
                                    ),
                                    state = estadoVisual,
                                    accesoPermitido = accesoPermitido,
                                    esOrganizador = estadoVisual == CheckInUiState.ORGANIZADOR ||
                                        estadoVisual == CheckInUiState.QR_CADUCADO ||
                                        esOrganizador,
                                    qrState = if (esModoDemo) interno.qrState else QrCheckInUiState.Inactivo,
                                    segundosQr = interno.segundosQr,
                                    esModoDemo = esModoDemo,
                                    mensajeFuncionPendiente = interno.mensajePendiente,
                                    fechaReferencia = hoy,
                                )
                            }
                        }
                    }
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(replayExpirationMillis = 0),
            initialValue = CheckInPantallaState(
                cargandoLobby = true,
                esModoDemo = esModoDemo,
                fechaReferencia = LocalDate.now(clock),
            ),
        )

    init {
        if (esModoDemo) {
            viewModelScope.launch {
                uiState
                    .map { Triple(it.lobby?.id, it.state, it.accesoPermitido) }
                    .distinctUntilChanged()
                    .collect { (lobbyId, estado, acceso) ->
                        if (lobbyId != null && acceso && estado == CheckInUiState.ORGANIZADOR) {
                            val cambioLobby = ultimoLobbyQrId != lobbyId
                            val sinQr = estadoInterno.value.qrState is QrCheckInUiState.Inactivo
                            if (cambioLobby || sinQr) {
                                ultimoLobbyQrId = lobbyId
                                cargarQrDemo(lobbyId, forzarRecarga = false)
                                iniciarTemporizadorDemo()
                            }
                        } else if (estado != CheckInUiState.ORGANIZADOR) {
                            jobTemporizador?.cancel()
                        }
                    }
            }
        }
    }

    fun cargar(lobbyId: String) {
        if (lobbyIdActual.value != lobbyId) {
            cancelarTrabajosDemo()
            cicloRenovacion = 0
            ultimoLobbyQrId = null
            estadoInterno.value = EstadoInternoCheckIn()
        }
        lobbyIdActual.value = lobbyId
    }

    fun reintentarCargaLobby() {
        recargaTrigger.value += 1
    }

    fun onEscanear() {
        if (!esModoDemo) {
            estadoInterno.update {
                it.copy(
                    mensajePendiente = "El escaneo real de códigos QR aún no está disponible. " +
                        "No se registró asistencia.",
                )
            }
            return
        }
        jobSimulacionDemo?.cancel()
        estadoInterno.update {
            it.copy(
                estadoDemo = CheckInUiState.ASISTENCIA_CONFIRMADA,
                mensajePendiente = "Vista previa de demostración (no guarda asistencia real).",
            )
        }
    }

    fun onValidarGps() {
        if (!esModoDemo) {
            estadoInterno.update {
                it.copy(
                    mensajePendiente = "La validación real por GPS aún no está disponible. " +
                        "No se registró asistencia.",
                )
            }
            return
        }
        if (jobSimulacionDemo?.isActive == true) return
        jobSimulacionDemo = viewModelScope.launch {
            estadoInterno.update {
                it.copy(
                    estadoDemo = CheckInUiState.VALIDANDO_GPS,
                    mensajePendiente = null,
                )
            }
            delay(900L)
            estadoInterno.update {
                it.copy(
                    estadoDemo = CheckInUiState.ASISTENCIA_CONFIRMADA,
                    mensajePendiente = "Vista previa GPS de demostración (no guarda asistencia real).",
                )
            }
        }
    }

    fun onRenovarCodigo() {
        if (!esModoDemo) return
        val lobbyId = uiState.value.lobby?.id ?: lobbyIdActual.value ?: return
        cicloRenovacion += 1
        estadoInterno.update {
            it.copy(
                segundosQr = DURACION_QR_DEMO_SEGUNDOS,
                estadoDemo = CheckInUiState.ORGANIZADOR,
                mensajePendiente = null,
            )
        }
        cargarQrDemo(lobbyId, forzarRecarga = true)
        iniciarTemporizadorDemo()
    }

    fun reintentarQr() {
        if (!esModoDemo) return
        val lobbyId = uiState.value.lobby?.id ?: lobbyIdActual.value ?: return
        cargarQrDemo(lobbyId, forzarRecarga = true)
    }

    fun seleccionarEstadoDemo(nuevoEstado: CheckInUiState) {
        if (!esModoDemo) return
        jobSimulacionDemo?.cancel()
        estadoInterno.update {
            it.copy(
                estadoDemo = nuevoEstado,
                segundosQr = if (nuevoEstado == CheckInUiState.ORGANIZADOR) {
                    DURACION_QR_DEMO_SEGUNDOS
                } else {
                    it.segundosQr
                },
                mensajePendiente = null,
            )
        }
        if (nuevoEstado == CheckInUiState.ORGANIZADOR) {
            val lobbyId = uiState.value.lobby?.id ?: lobbyIdActual.value
            if (lobbyId != null) {
                if (estadoInterno.value.qrState is QrCheckInUiState.Inactivo ||
                    estadoInterno.value.qrState is QrCheckInUiState.Error
                ) {
                    cargarQrDemo(lobbyId, forzarRecarga = false)
                }
                iniciarTemporizadorDemo()
            }
        } else {
            jobTemporizador?.cancel()
        }
    }

    private fun cargarQrDemo(lobbyId: String, forzarRecarga: Boolean) {
        if (!esModoDemo) return
        jobQr?.cancel()
        val payloadPublico = "vamospues-demo-qr-$cicloRenovacion"
        estadoInterno.update { it.copy(qrState = QrCheckInUiState.Cargando) }
        jobQr = viewModelScope.launch {
            // El QR de demostración nunca registra asistencia ni escribe en Room.
            val resultado = qrRepository.obtenerQrBitmap(
                identificadorPublico = payloadPublico,
                forzarRecarga = forzarRecarga,
            )
            estadoInterno.update { actual ->
                actual.copy(
                    qrState = when (resultado) {
                        is Resultado.Exito -> QrCheckInUiState.Listo(resultado.datos)
                        is Resultado.Error -> QrCheckInUiState.Error(resultado.mensaje)
                    },
                )
            }
        }
    }

    private fun iniciarTemporizadorDemo() {
        if (!esModoDemo) return
        jobTemporizador?.cancel()
        jobTemporizador = viewModelScope.launch {
            var restante = DURACION_QR_DEMO_SEGUNDOS
            estadoInterno.update { it.copy(segundosQr = restante) }
            while (restante > 0) {
                delay(1_000L)
                restante -= 1
                estadoInterno.update { it.copy(segundosQr = restante) }
            }
            estadoInterno.update { it.copy(estadoDemo = CheckInUiState.QR_CADUCADO) }
        }
    }

    private fun cancelarTrabajosDemo() {
        jobQr?.cancel()
        jobTemporizador?.cancel()
        jobSimulacionDemo?.cancel()
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val dependencias = VamosPuesDependencias.obtener(context)
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CheckInViewModel(
                        lobbyRepository = dependencias.lobbyRepository,
                        identidadLocal = dependencias.identidadLocal,
                        qrRepository = dependencias.qrRepository,
                    ) as T
                }
            }
        }
    }
}
