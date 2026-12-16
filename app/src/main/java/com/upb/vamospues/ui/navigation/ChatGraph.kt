package com.upb.vamospues.ui.navigation

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.compose.composable
import com.upb.vamospues.Config
import com.upb.vamospues.data.FakeData
import com.upb.vamospues.data.remote.vamospues.moderacion.TipoContenido
import com.upb.vamospues.ui.screens.reportar.ReporteRemotoSheet
import com.upb.vamospues.data.VamosPuesDependencias
import com.upb.vamospues.model.enums.EstadoParticipacion
import com.upb.vamospues.model.estado.Finalizado
import com.upb.vamospues.model.estado.Activo
import com.upb.vamospues.model.estado.EnProceso
import com.upb.vamospues.model.estado.Lleno
import com.upb.vamospues.ui.components.DemoEstadoSelector
import com.upb.vamospues.ui.screens.chat.ChatScreen
import com.upb.vamospues.ui.screens.chat.ChatUiState
import com.upb.vamospues.ui.screens.chat.ChatViewModel
import com.upb.vamospues.ui.screens.chat.ChatViewModelFactory
import com.upb.vamospues.ui.screens.mislobbies.MisLobbiesScreen
import com.upb.vamospues.ui.screens.mislobbies.MisLobbiesUiState
import com.upb.vamospues.ui.screens.mislobbies.MisLobbiesViewModel
import com.upb.vamospues.ui.screens.chat.EncuestaChatUi
import com.upb.vamospues.ui.screens.chat.MensajeChatUi
import com.upb.vamospues.ui.screens.chat.encuestaChatDemo
import com.upb.vamospues.ui.screens.chat.mensajesChatDemo
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val MinimoConfirmados = 1
private const val ConfirmadosDemoBloqueado = 0
private const val DemoraReintentoMs = 850L

fun NavGraphBuilder.chatGraph(
    onChat: (String) -> Unit,
    onExplorar: () -> Unit,
    onVolver: () -> Unit,
) {
    composable(Rutas.CHAT) {
        if (Config.modoDemoEnUi()) ChatDestinoDemo("lobby-1", onVolver)
        else SeleccionarConversacion(onChat, onExplorar)
    }
    composable(
        route = Rutas.CHAT_LOBBY,
        arguments = listOf(navArgument(Rutas.ARG_LOBBY_ID) { type = NavType.StringType }),
    ) { entrada ->
        val lobbyId = entrada.arguments?.getString(Rutas.ARG_LOBBY_ID).orEmpty()
        if (Config.modoDemoEnUi()) ChatDestinoDemo(lobbyId, onVolver)
        else ChatDestinoReal(entrada, lobbyId, onVolver)
    }
}

@Composable
private fun SeleccionarConversacion(onChat: (String) -> Unit, onExplorar: () -> Unit) {
    val modelo: MisLobbiesViewModel = viewModel(factory = MisLobbiesViewModel.factory(LocalContext.current))
    val estado by modelo.uiState.collectAsStateWithLifecycle()
    val tab by modelo.tab.collectAsStateWithLifecycle()
    val candidatos = (estado as? MisLobbiesUiState.Contenido)?.let { contenido ->
        contenido.copy(participaciones = contenido.participaciones.filter {
            it.estadoParticipacion == EstadoParticipacion.CONFIRMADA
        })
    } ?: estado
    MisLobbiesScreen(candidatos, tab, modelo::seleccionarTab, onChat, onExplorar, modelo::reintentar)
}

@Composable
private fun ChatDestinoReal(entrada: NavBackStackEntry, lobbyId: String, onVolver: () -> Unit) {
    val contexto = LocalContext.current
    val factory = remember(contexto, lobbyId) {
        ChatViewModelFactory(lobbyId, VamosPuesDependencias.obtener(contexto).chatRepository)
    }
    val modelo: ChatViewModel = viewModel(viewModelStoreOwner = entrada, factory = factory)
    val estado by modelo.uiState.collectAsStateWithLifecycle()
    var reporteId by remember(estado.estado is ChatUiState.SinAcceso) { mutableStateOf<String?>(null) }

    LaunchedEffect(entrada, modelo, contexto) {
        entrada.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val red = contexto.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            val redInicial = red?.activeNetwork?.takeIf {
                red.getNetworkCapabilities(it)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
            }
            val callback = object : ConnectivityManager.NetworkCallback() {
                private var validada: Network? = redInicial

                override fun onCapabilitiesChanged(network: Network, capacidades: NetworkCapabilities) {
                    if (capacidades.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) {
                        if (validada != network) modelo.refrescar()
                        validada = network
                    } else if (validada == network) {
                        validada = null
                    }
                }

                override fun onLost(network: Network) {
                    if (validada == network) validada = null
                }
            }
            val registrado = if (red == null) false else try {
                red.registerDefaultNetworkCallback(callback)
                true
            } catch (_: SecurityException) {
                false
            } catch (_: RuntimeException) {
                false
            }
            modelo.mostrar(true)
            try {
                awaitCancellation()
            } finally {
                modelo.mostrar(false)
                if (registrado) red?.unregisterNetworkCallback(callback)
            }
        }
    }

    ChatScreen(
        state = estado.estado,
        tituloLobby = estado.tituloLobby,
        confirmados = estado.confirmados,
        borrador = estado.borrador,
        onBorradorChange = modelo::cambiarBorrador,
        onEnviar = modelo::enviar,
        onVotar = { _, _ -> },
        onCompartirUbicacion = null,
        onReintentar = modelo::refrescar,
        onVolver = onVolver,
        esperaConfirmados = estado.esperaConfirmados,
        enviando = estado.enviando,
        errorEnvio = estado.errorEnvio,
        errorActualizacion = estado.errorActualizacion,
        onCargarAnteriores = if (estado.hayAnteriores) modelo::cargarAnteriores else null,
        cargandoAnteriores = estado.cargandoAnteriores,
        lobbyCancelado = estado.lobbyCancelado,
        onReportarMensaje = { reporteId = it },
    )
    reporteId?.let { ReporteRemotoSheet(TipoContenido.MENSAJE, it) { reporteId = null } }
}

@Composable
private fun ChatDestinoDemo(lobbyId: String, onVolver: () -> Unit) {
    val lobby = remember(lobbyId) { FakeData.lobbies.firstOrNull { it.id == lobbyId } }
    val confirmados = lobby?.participaciones?.count { it.estado == EstadoParticipacion.CONFIRMADA && it.participante.id != lobby.organizador.id } ?: 0
    val conversacionDemo = remember { ChatUiState.Conversacion(mensajesChatDemo, listOf(encuestaChatDemo)) }
    val soloLecturaDemo = remember { ChatUiState.SoloLectura(mensajesChatDemo, listOf(encuestaChatDemo)) }
    val estadoLobby = lobby?.estadoActual
    val habilitado = estadoLobby is Activo || estadoLobby is Lleno || estadoLobby is EnProceso
    val usuario = FakeData.usuarioActual
    val accesoDemo = lobby?.organizador?.id == usuario.id || lobby?.participaciones.orEmpty().any {
        it.participante.id == usuario.id && it.estado == EstadoParticipacion.CONFIRMADA
    }
    val estadoPorDefecto = when {
        lobby == null -> ChatUiState.Error
        !accesoDemo -> ChatUiState.SinAcceso
        estadoLobby is Finalizado -> soloLecturaDemo
        !habilitado || confirmados < MinimoConfirmados -> ChatUiState.Bloqueado
        else -> conversacionDemo
    }

    var state by remember { mutableStateOf(estadoPorDefecto) }
    var borrador by rememberSaveable { mutableStateOf("") }
    var reintentando by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val estadosDemo = remember {
        linkedMapOf(
            "Conversación" to conversacionDemo,
            "Sin mensajes" to ChatUiState.SinMensajes,
            "Bloqueado" to ChatUiState.Bloqueado,
            "Solo lectura" to soloLecturaDemo,
            "Cargando" to ChatUiState.Cargando,
            "Error" to ChatUiState.Error,
            "Sin acceso" to ChatUiState.SinAcceso,
        )
    }

    LaunchedEffect(reintentando) {
        if (reintentando) {
            delay(DemoraReintentoMs)
            state = estadoPorDefecto
            reintentando = false
        }
    }

    ChatScreen(
        state = state,
        tituloLobby = lobby?.titulo.orEmpty(),
        confirmados = if (state == ChatUiState.Bloqueado && Config.modoDemoEnUi()) ConfirmadosDemoBloqueado else confirmados,
        borrador = borrador,
        onBorradorChange = { borrador = it },
        onEnviar = {
            val texto = borrador.trim()
            val conversacion = when (val actual = state) {
                is ChatUiState.Conversacion -> actual
                ChatUiState.SinMensajes -> ChatUiState.Conversacion(emptyList())
                else -> null
            }
            if (texto.isNotEmpty() && conversacion != null) {
                val mensaje = MensajeChatUi(UUID.randomUUID().toString(), "Tú", texto, LocalTime.now(), true)
                state = conversacion.copy(mensajes = conversacion.mensajes + mensaje)
                borrador = ""
            }
        },
        onVotar = { encuestaId, opcionId ->
            val conversacion = state as? ChatUiState.Conversacion
            if (conversacion != null) {
                state = conversacion.copy(encuestas = conversacion.encuestas.map { encuesta ->
                    if (encuesta.id == encuestaId) cambiarVoto(encuesta, opcionId) else encuesta
                })
            }
        },
        onCompartirUbicacion = {
            scope.launch { snackbar.showSnackbar("Ubicación compartida (demo).") }
        },
        onReintentar = {
            state = ChatUiState.Cargando
            reintentando = true
        },
        snackbarHostState = snackbar,
        onVolver = onVolver,
        esperaConfirmados = state == ChatUiState.Bloqueado && (habilitado || estadoPorDefecto != ChatUiState.Bloqueado),
        selectorDemo = if (Config.modoDemoEnUi()) {
            {
                DemoEstadoSelector(
                    estados = estadosDemo.keys.toList(),
                    estadoActual = estadosDemo.entries.first { it.value::class == state::class }.key,
                    onEstadoSelected = { etiqueta ->
                        val seleccionado = estadosDemo.getValue(etiqueta)
                        if (seleccionado::class != state::class) {
                            reintentando = false
                            state = seleccionado
                        }
                    },
                )
            }
        } else null,
    )
}

private fun cambiarVoto(encuesta: EncuestaChatUi, opcionId: String): EncuestaChatUi {
    val anterior = encuesta.opcionSeleccionadaId
    if (anterior == opcionId || encuesta.opciones.none { it.id == opcionId }) return encuesta
    return encuesta.copy(
        opcionSeleccionadaId = opcionId,
        opciones = encuesta.opciones.map { opcion ->
            when (opcion.id) {
                opcionId -> opcion.copy(votos = opcion.votos + 1)
                anterior -> opcion.copy(votos = (opcion.votos - 1).coerceAtLeast(0))
                else -> opcion
            }
        },
    )
}
