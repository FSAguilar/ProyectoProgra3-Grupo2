package com.upb.vamospues.ui.navigation

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import android.content.ActivityNotFoundException
import androidx.compose.runtime.DisposableEffect
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier
import com.upb.vamospues.ui.screens.reportar.ReporteRemotoSheet
import com.upb.vamospues.data.remote.vamospues.moderacion.TipoContenido
import com.upb.vamospues.model.estado.Activo
import com.upb.vamospues.model.estado.Lleno
import com.upb.vamospues.model.estado.EnProceso
import com.upb.vamospues.model.estado.PendienteModeracion
import com.upb.vamospues.model.estado.Bloqueado
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.upb.vamospues.model.enums.EstadoParticipacion
import com.upb.vamospues.ui.components.StaticLocationMap
import com.upb.vamospues.ui.screens.detalle.*
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.upb.vamospues.Config
import com.upb.vamospues.data.FakeData
import com.upb.vamospues.ui.components.DemoEstadoSelector
import com.upb.vamospues.ui.screens.detalle.AccionDetalle
import com.upb.vamospues.model.Ubicacion
import com.upb.vamospues.model.enums.Visibilidad
import com.upb.vamospues.ui.screens.detalle.DetalleLobbyScreen
import com.upb.vamospues.ui.screens.detalle.DetalleUiState
import com.upb.vamospues.ui.screens.detalle.accionPorDefecto
import com.upb.vamospues.ui.screens.detalle.detalleLobbyUi
import com.upb.vamospues.ui.screens.reportar.EnvioReporte
import com.upb.vamospues.ui.screens.reportar.ReportarLobbySheet
import com.upb.vamospues.ui.screens.reportar.ReportarUiState
import com.upb.vamospues.ui.screens.reportar.VarianteReporte
import com.upb.vamospues.ui.screens.reportar.conVariante
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val DemoraCargaMs = 850L
private const val DemoraEnvioMs = 1_200L
private const val EtiquetaCargando = "Cargando"
private const val EtiquetaError = "Error"
private const val EtiquetaMenu = "Menú Reportar"

private enum class Carga { LISTO, CARGANDO, ERROR }

/**
 * @param onVolver flecha atrás de la barra superior. Si es null se usa el dispatcher de atrás;
 * NavGraph pasa navigateUp() porque el dispatcher programático no siempre llegaba al NavHost.
 */
fun NavGraphBuilder.detalleGraph(
    onCheckIn: (String) -> Unit,
    onVolver: (() -> Unit)? = null,
    onChat: (String) -> Unit = {},
) {
    composable(
        route = Rutas.DETALLE,
        arguments = listOf(
            navArgument(Rutas.ARG_LOBBY_ID) { type = NavType.StringType },
            navArgument(Rutas.ARG_EDITAR) { type = NavType.BoolType; defaultValue = false },
        ),
    ) { entrada ->
        val lobbyId = entrada.arguments?.getString(Rutas.ARG_LOBBY_ID).orEmpty()
        val regreso = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        DetalleDestino(
            lobbyId, onVolver = onVolver ?: { regreso?.onBackPressed(); Unit },
            onCheckIn = onCheckIn, onChat = onChat,
            editarInicial = entrada.arguments?.getBoolean(Rutas.ARG_EDITAR) == true,
        )
    }
}

@Composable
private fun DetalleDestino(
    lobbyId: String, onVolver: () -> Unit, onCheckIn: (String) -> Unit, onChat: (String) -> Unit,
    editarInicial: Boolean,
) {
    if (!Config.modoDemoEnUi()) {
        DetallePersistido(lobbyId, onVolver, onCheckIn, onChat, editarInicial)
        return
    }
    val usuario = FakeData.usuarioActual
    val lobby = remember(lobbyId) { FakeData.lobbies.firstOrNull { it.id == lobbyId } }
    // En modo demo el evento se presenta como "hoy", igual que en Check-in.
    val datos = remember(lobby) {
        lobby?.let { detalleLobbyUi(it, usuario, it.fechaHora.toLocalDate()) }
    }
    val accionInicial = remember(lobby) { lobby?.let { accionPorDefecto(it, usuario) } ?: AccionDetalle.UNIRME }

    // Estado solo de UI: nunca se llama a unirseALobby() ni a reportarLobby() sobre FakeData.
    var accion by rememberSaveable(lobbyId) { mutableStateOf(accionInicial) }
    var unidoDemo by rememberSaveable(lobbyId) { mutableStateOf(false) }
    var carga by rememberSaveable(lobbyId) { mutableStateOf(Carga.LISTO) }
    var reintentando by remember { mutableStateOf(false) }
    var menuAbierto by rememberSaveable(lobbyId) { mutableStateOf(false) }

    var hojaVisible by rememberSaveable(lobbyId) { mutableStateOf(false) }
    var reporte by remember(lobbyId) { mutableStateOf(ReportarUiState()) }
    var envioSimulado by remember { mutableStateOf(false) }

    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(reintentando) {
        if (reintentando) {
            delay(DemoraCargaMs)
            carga = Carga.LISTO
            reintentando = false
        }
    }

    LaunchedEffect(envioSimulado) {
        if (envioSimulado) {
            delay(DemoraEnvioMs)
            if (reporte.envio == EnvioReporte.ENVIANDO) reporte = reporte.copy(envio = EnvioReporte.ENVIADO)
            envioSimulado = false
        }
    }

    val state = when {
        datos == null -> DetalleUiState.Error(noEncontrado = true)
        carga == Carga.CARGANDO -> DetalleUiState.Cargando
        carga == Carga.ERROR -> DetalleUiState.Error()
        else -> DetalleUiState.Contenido(
            lobby = if (unidoDemo) datos.copy(confirmados = datos.confirmados + 1) else datos,
            accion = accion,
        )
    }

    DetalleLobbyScreen(
        state = state,
        menuAbierto = menuAbierto,
        onMenuAbiertoChange = { menuAbierto = it },
        onVolver = onVolver,
        onReportar = {
            if (reporte.envio == EnvioReporte.ENVIADO) reporte = ReportarUiState()
            hojaVisible = true
        },
        onComoLlegar = {
            scope.launch { snackbar.showSnackbar("Cómo llegar: los mapas no están disponibles en la demo.") }
        },
        onAccion = { seleccionada ->
            when (seleccionada) {
                AccionDetalle.UNIRME -> {
                    if (datos != null && !unidoDemo && datos.cuposDisponibles > 0) unidoDemo = true
                    accion = AccionDetalle.CHECK_IN
                    scope.launch { snackbar.showSnackbar("Te uniste al lobby (demo).") }
                }
                AccionDetalle.SOLICITAR -> {
                    accion = AccionDetalle.PENDIENTE
                    scope.launch { snackbar.showSnackbar("Solicitud enviada al organizador (demo).") }
                }
                AccionDetalle.CHECK_IN -> onCheckIn(lobbyId)
                else -> Unit
            }
        },
        onReintentar = {
            carga = Carga.CARGANDO
            reintentando = true
        },
        snackbarHostState = snackbar,
        selectorDemo = if (Config.modoDemoEnUi() && datos != null) {
            {
                val etiquetas = AccionDetalle.entries.map { it.etiqueta } +
                    listOf(EtiquetaCargando, EtiquetaError, EtiquetaMenu)
                DemoEstadoSelector(
                    estados = etiquetas,
                    estadoActual = when {
                        carga == Carga.CARGANDO -> EtiquetaCargando
                        carga == Carga.ERROR -> EtiquetaError
                        menuAbierto -> EtiquetaMenu
                        else -> accion.etiqueta
                    },
                    onEstadoSelected = { etiqueta ->
                        reintentando = false
                        when (etiqueta) {
                            EtiquetaCargando -> carga = Carga.CARGANDO
                            EtiquetaError -> carga = Carga.ERROR
                            EtiquetaMenu -> {
                                carga = Carga.LISTO
                                menuAbierto = true
                            }
                            else -> {
                                carga = Carga.LISTO
                                menuAbierto = false
                                accion = AccionDetalle.entries.first { it.etiqueta == etiqueta }
                            }
                        }
                    },
                )
            }
        } else null,
    )

    if (hojaVisible && state is DetalleUiState.Contenido) {
        ReportarLobbySheet(
            state = reporte,
            onMotivoChange = { reporte = reporte.copy(motivo = it) },
            onDetalleChange = { reporte = reporte.copy(detalle = it) },
            onEnviar = {
                if (reporte.puedeEnviar) {
                    reporte = reporte.copy(envio = EnvioReporte.ENVIANDO)
                    envioSimulado = true
                }
            },
            onCerrar = {
                hojaVisible = false
                envioSimulado = false
                // Si falló o se cerró sin enviar, se conserva el borrador para el siguiente intento.
                if (reporte.envio == EnvioReporte.ENVIANDO) reporte = reporte.copy(envio = EnvioReporte.ERROR)
            },
            selectorDemo = if (Config.modoDemoEnUi()) {
                {
                    DemoEstadoSelector(
                        estados = VarianteReporte.entries.map { it.etiqueta },
                        estadoActual = VarianteReporte.de(reporte).etiqueta,
                        onEstadoSelected = { etiqueta ->
                            envioSimulado = false
                            reporte = reporte.conVariante(VarianteReporte.entries.first { it.etiqueta == etiqueta })
                        },
                    )
                }
            } else null,
        )
    }
}

@Composable
private fun DetallePersistido(
    lobbyId: String, onVolver: () -> Unit, onCheckIn: (String) -> Unit, onChat: (String) -> Unit,
    editarInicial: Boolean,
) {
    val context = LocalContext.current
    val vm: DetalleViewModel = viewModel(factory = DetalleViewModel.factory(context))
    val climaVm: WeatherViewModel = viewModel(factory = WeatherViewModel.Factory)
    val mapaVm: MapaDetalleViewModel = viewModel(factory = MapaDetalleViewModel.Factory)
    val state by vm.uiState.collectAsStateWithLifecycle()
    val clima by climaVm.uiState.collectAsStateWithLifecycle()
    val mapa by mapaVm.uiState.collectAsStateWithLifecycle()
    val contenido = state as? DetalleUiState.Contenido
    val lobby = contenido?.lobbyPersistido
    val usuarioId = contenido?.usuarioActualId
    val resumen = lobby?.resumen
    val consulta = resumen?.let(ConsultaClima::desde)
    val ubicacionPublica = if (consulta?.esPublica == true && resumen.nombreLugar != null) {
        Ubicacion(consulta.latitud, consulta.longitud, resumen.nombreLugar, lobby.direccion.orEmpty(), lobby.referencia.orEmpty())
    } else null
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var menu by rememberSaveable(lobbyId, usuarioId) { mutableStateOf(false) }
    var gestion by rememberSaveable(lobbyId) { mutableStateOf(false) }
    var reportando by rememberSaveable(lobbyId, usuarioId) { mutableStateOf(false) }
    var operacion by rememberSaveable(lobbyId, usuarioId) { mutableStateOf<String?>(null) }
    var avisoGestion by rememberSaveable(lobbyId, usuarioId) { mutableStateOf<String?>(null) }
    val ocupado by vm.operando.collectAsStateWithLifecycle()
    val propio = resumen?.organizadorId != null && resumen.organizadorId == usuarioId
    val estadoLobby = resumen?.estado
    val previoAlEvento = estadoLobby is Activo || estadoLobby is Lleno || estadoLobby is PendienteModeracion
    val editable = previoAlEvento || (estadoLobby is Bloqueado && lobby.motivoRechazo != null && !resumen.cancelado)
    val cancelable = previoAlEvento || estadoLobby is EnProceso
    val acciones = buildList<Pair<String, () -> Unit>> {
        if (propio) {
            if (editable) add("Editar lobby" to { operacion = "Editar lobby" })
            add("Gestionar participantes" to { gestion = true })
            if (cancelable) add("Cancelar lobby" to { operacion = "Cancelar lobby" })
            if (previoAlEvento && lobby?.sinDependencias == true) {
                add("Eliminar lobby" to { operacion = "Eliminar lobby" })
            }
        } else if (lobby != null) add("Reportar" to { reportando = true })
    }

    var edicionInicialConsumida by rememberSaveable(lobbyId) { mutableStateOf(false) }
    LaunchedEffect(editarInicial, propio, editable) {
        if (editarInicial && propio && editable && !edicionInicialConsumida) {
            operacion = "Editar lobby"
            edicionInicialConsumida = true
        }
    }
    LaunchedEffect(lobbyId) { vm.cargar(lobbyId) }
    LaunchedEffect(consulta) { climaVm.cargar(consulta) }
    LaunchedEffect(ubicacionPublica) { mapaVm.cargar(ubicacionPublica) }
    DisposableEffect(climaVm, mapaVm) {
        onDispose {
            climaVm.cargar(null)
            mapaVm.cargar(null)
        }
    }
    LaunchedEffect(vm) {
        vm.eventos.collect { evento ->
            when (evento) {
                is EventoDetalle.NavegarCheckIn -> onCheckIn(evento.lobbyId)
                is EventoDetalle.Mensaje -> {
                    if (gestion || operacion != null) avisoGestion = evento.texto
                    else snackbar.showSnackbar(evento.texto)
                }
                is EventoDetalle.LobbyActualizado -> {
                    operacion = null
                    avisoGestion = null
                    snackbar.showSnackbar(evento.mensaje)
                    if (evento.eliminado) onVolver()
                }
                is EventoDetalle.NoDisponible -> snackbar.showSnackbar(evento.texto)
                is EventoDetalle.Participacion -> when (val resultado = evento.evento) {
                    is EventoParticipacion.Actualizada -> if (gestion) avisoGestion = "Participación actualizada" else Unit
                    is EventoParticipacion.Fallida -> if (gestion) avisoGestion = resultado.mensaje else snackbar.showSnackbar(resultado.mensaje)
                }
            }
        }
    }

    DetalleLobbyScreen(
        state = state,
        menuAbierto = menu,
        onMenuAbiertoChange = { menu = it },
        onVolver = onVolver,
        onReportar = { reportando = true },
        accionesMenu = acciones,
        onComoLlegar = {
            val destino = ubicacionPublica
            if (destino == null) {
                scope.launch { snackbar.showSnackbar("Cómo llegar solo está disponible para lobbies públicos.") }
            } else {
                val coordenadas = "${destino.latitud},${destino.longitud}"
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$coordenadas?q=$coordenadas")))
                } catch (_: ActivityNotFoundException) {
                    scope.launch { snackbar.showSnackbar("No hay una aplicación de mapas disponible.") }
                }
            }
        },
        onAccion = { vm.ejecutarAccionPrincipal() },
        onReintentar = vm::reintentar,
        snackbarHostState = snackbar,
        clima = consulta?.let { { WeatherSection(clima, climaVm::reintentar) } },
        mapa = ubicacionPublica?.let { lugar -> { StaticLocationMap(mapa?.imagen.takeIf { mapa?.ubicacion == lugar }) } },
        participacion = lobby?.let { actual ->
            {
                Column {
                    val esOrganizador = actual.resumen.organizadorId == usuarioId
                    if (esOrganizador && actual.resumen.visibilidad == Visibilidad.PRIVADO) {
                        Text("ID del lobby: ${actual.resumen.id}")
                        Text(actual.codigoInvitacion?.let { "Código de invitación: $it" } ?: "Código de invitación no disponible.")
                    }
                    val inscripcion = actual.participantesVisibles?.firstOrNull { it.usuarioId == usuarioId }
                    if (esOrganizador || inscripcion?.estado == EstadoParticipacion.CONFIRMADA ||
                        actual.resumen.estadoParticipacion == EstadoParticipacion.CONFIRMADA
                    ) {
                        TextButton(onClick = { onChat(actual.resumen.id) }) { Text("Abrir chat") }
                    }
                    if (inscripcion?.estado in setOf(EstadoParticipacion.PENDIENTE, EstadoParticipacion.CONFIRMADA)) {
                        TextButton(onClick = vm::cancelarParticipacion) { Text("Cancelar participación") }
                    }
                    if (esOrganizador) {
                        actual.motivoRechazo?.let { Text("Motivo del rechazo: $it") }
                    }
                }
            }
        },
    )

    if (gestion && propio) {
        GestionParticipantesSheet(lobbyId, lobby.participantesVisibles,
            puedeAceptar = resumen?.estado is Activo && (resumen.cuposDisponibles() ?: 0) > 0,
            puedeRechazar = resumen?.estado is Activo || resumen?.estado is Lleno,
            procesando = ocupado, aviso = avisoGestion, onReintentar = vm::reintentar,
            onResolver = { id, aprobar -> avisoGestion = null; vm.resolverSolicitud(id, aprobar) },
            onCerrar = { gestion = false; avisoGestion = null },
        )
    }
    if (reportando && lobby != null) ReporteRemotoSheet(TipoContenido.LOBBY, lobbyId) { reportando = false }
    val seleccion = operacion
    if (seleccion != null && propio) {
        var titulo by rememberSaveable(seleccion, lobbyId) { mutableStateOf(resumen?.titulo.orEmpty()) }
        var descripcion by rememberSaveable(seleccion, lobbyId) { mutableStateOf(resumen?.descripcion.orEmpty()) }
        val editando = seleccion == "Editar lobby"
        val cambioDeContenido = titulo.trim() != resumen?.titulo || descripcion.trim() != resumen?.descripcion
        AlertDialog(
            onDismissRequest = { if (!ocupado) { operacion = null; avisoGestion = null } },
            title = { Text(seleccion) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (editando) {
                        Text("Los cambios pasarán por revisión. Se conservarán las participaciones y los mensajes.")
                        OutlinedTextField(titulo, { titulo = it }, label = { Text("Título") }, enabled = !ocupado)
                        OutlinedTextField(descripcion, { descripcion = it }, label = { Text("Descripción") }, enabled = !ocupado)
                    } else {
                        Text(if (seleccion == "Eliminar lobby")
                            "Se eliminará definitivamente. Esta acción solo está disponible para lobbies sin historial asociado."
                        else "El lobby dejará de aceptar solicitudes. Se conservarán las participaciones y el historial del chat.")
                    }
                    if (ocupado) LinearProgressIndicator(Modifier.fillMaxWidth())
                    avisoGestion?.let { Text(it) }
                }
            },
            confirmButton = {
                TextButton(enabled = !ocupado && (!editando || cambioDeContenido && titulo.isNotBlank() && descripcion.isNotBlank()),
                    onClick = {
                        avisoGestion = null
                        when (seleccion) {
                            "Editar lobby" -> vm.editarLobby(titulo, descripcion)
                            "Eliminar lobby" -> vm.eliminarLobby()
                            else -> vm.cancelarLobby()
                        }
                    }) { Text(if (editando) "Guardar cambios" else "Confirmar") }
            },
            dismissButton = {
                TextButton(enabled = !ocupado, onClick = { operacion = null; avisoGestion = null }) { Text("Volver") }
            },
        )
    }
}
