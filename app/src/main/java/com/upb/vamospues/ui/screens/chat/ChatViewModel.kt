package com.upb.vamospues.ui.screens.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upb.vamospues.data.chat.AccesoChat
import com.upb.vamospues.data.chat.CHAT_MAXIMO_TEXTO
import com.upb.vamospues.data.chat.ChatRepository
import com.upb.vamospues.data.chat.CursorChat
import com.upb.vamospues.data.chat.PaginaChat
import com.upb.vamospues.data.chat.RespuestaChat
import com.upb.vamospues.model.MensajeChat
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZoneId
import java.util.UUID

data class ChatPantalla(
    val estado: ChatUiState = ChatUiState.Cargando,
    val tituloLobby: String = "",
    val confirmados: Int = 0,
    val minimoConfirmados: Int = 0,
    val esperaConfirmados: Boolean = false,
    val borrador: String = "",
    val enviando: Boolean = false,
    val cargandoAnteriores: Boolean = false,
    val hayAnteriores: Boolean = false,
    val errorEnvio: String? = null,
    val errorActualizacion: String? = null,
    val lobbyCancelado: Boolean = false,
)

class ChatViewModel(
    private val lobbyId: String,
    private val repositorio: ChatRepository,
    private val zona: () -> ZoneId = ZoneId::systemDefault,
    private val crearId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {
    private data class Pendiente(val id: String, val texto: String)

    private val estado = MutableStateFlow(ChatPantalla())
    val uiState = estado.asStateFlow()
    private val visible = MutableStateFlow(false)
    private val peticion = Mutex()
    private var alcanceVisible: CoroutineScope? = null
    private var sesion: UsuarioAutenticado? = null
    private var pagina: PaginaChat? = null
    private var anterior: CursorChat? = null
    private var nuevo: CursorChat? = null
    private var sinAcceso = false
    private var pendiente: Pendiente? = null
    private val mensajes = linkedMapOf<String, MensajeChat>()

    init {
        if (lobbyId.isBlank() || lobbyId.length > 128 || lobbyId != lobbyId.trim()) {
            estado.value = ChatPantalla(estado = ChatUiState.Error, errorActualizacion = "Lobby inválido.")
        } else {
            viewModelScope.launch {
                repositorio.observarSesion().collectLatest { identidad ->
                    sesion = identidad
                    limpiar(sinPermiso = identidad == null)
                    if (identidad != null) {
                        visible.collectLatest { abierta ->
                            if (abierta) observarConversacion(identidad)
                        }
                    }
                }
            }
        }
    }

    fun mostrar(valor: Boolean) { visible.value = valor }

    fun cambiarBorrador(texto: String) {
        if (!puedeEnviar() || estado.value.enviando) return
        estado.value = estado.value.copy(borrador = texto, errorEnvio = null)
    }

    fun refrescar() { repositorio.invalidar(lobbyId) }

    fun enviar() {
        val alcance = alcanceVisible ?: return
        val identidad = sesion ?: return
        val actual = estado.value
        if (!visible.value || !puedeEnviar() || actual.enviando) return
        val texto = actual.borrador.trim()
        if (texto.isBlank() || texto.codePointCount(0, texto.length) > CHAT_MAXIMO_TEXTO) {
            estado.value = actual.copy(errorEnvio = "Escribe entre 1 y 2000 caracteres.")
            return
        }
        val envio = pendiente?.takeIf { it.texto == texto } ?: Pendiente(crearId(), texto)
        pendiente = envio
        estado.value = actual.copy(enviando = true, errorEnvio = null)
        alcance.launch {
            try {
                peticion.withLock {
                    if (!puedeEnviar()) return@withLock
                    val resultado = repositorio.enviar(identidad, lobbyId, envio.id, envio.texto)
                    currentCoroutineContext().ensureActive()
                    when (resultado) {
                        is Resultado.Error -> estado.value = estado.value.copy(errorEnvio = resultado.mensaje)
                        is Resultado.Exito -> when (val respuesta = resultado.datos) {
                            RespuestaChat.SinAcceso -> limpiar(sinPermiso = true)
                            RespuestaChat.Revalidar -> {
                                limpiar(sinPermiso = false, conservarBorrador = true)
                                refrescar()
                            }
                            is RespuestaChat.Datos -> {
                                mensajes[respuesta.valor.id] = respuesta.valor
                                pendiente = null
                                estado.value = estado.value.copy(borrador = "")
                                pagina?.let { presentar(it, identidad.uid) }
                                refrescar()
                            }
                        }
                    }
                }
            } finally {
                estado.value = estado.value.copy(enviando = false)
            }
        }
    }

    fun cargarAnteriores() {
        val alcance = alcanceVisible ?: return
        val identidad = sesion ?: return
        if (!visible.value || !estado.value.hayAnteriores || estado.value.cargandoAnteriores) return
        estado.value = estado.value.copy(cargandoAnteriores = true, errorActualizacion = null)
        alcance.launch {
            try {
                peticion.withLock {
                    val cursor = anterior ?: return@withLock
                    solicitar(identidad, antes = cursor)
                }
            } finally {
                estado.value = estado.value.copy(cargandoAnteriores = false)
            }
        }
    }

    private suspend fun observarConversacion(identidad: UsuarioAutenticado) = supervisorScope {
        val avisos = Channel<Unit>(Channel.CONFLATED)
        val observador = launch(start = CoroutineStart.UNDISPATCHED) {
            repositorio.observarInvalidaciones(lobbyId).collect { avisos.trySend(Unit) }
        }
        alcanceVisible = this
        try {
            var demora = 5_000L
            while (true) {
                var exito = true
                for (paginaPendiente in 1..4) {
                    val resultado = peticion.withLock { solicitar(identidad, despues = nuevo) }
                    if (resultado == null) {
                        exito = false
                        break
                    }
                    if (!resultado) break
                }
                demora = if (exito) 5_000L else (demora * 2).coerceAtMost(60_000L)
                when {
                    sinAcceso || (pagina?.let { it.acceso == AccesoChat.BLOQUEADO && !it.esperaConfirmados } == true) ->
                        avisos.receive()
                    else -> {
                        val pausa = if (pagina?.acceso == AccesoChat.BLOQUEADO) maxOf(demora, 30_000L) else demora
                        withTimeoutOrNull(pausa) { avisos.receive() }
                    }
                }
            }
        } finally {
            alcanceVisible = null
            observador.cancel()
            avisos.cancel()
            estado.value = estado.value.copy(enviando = false, cargandoAnteriores = false)
        }
    }

    /** Devuelve si faltan páginas en la dirección solicitada, o null ante un fallo transitorio. */
    private suspend fun solicitar(
        identidad: UsuarioAutenticado, antes: CursorChat? = null, despues: CursorChat? = null,
    ): Boolean? {
        val resultado = repositorio.obtener(identidad, lobbyId, antes, despues)
        currentCoroutineContext().ensureActive()
        when (resultado) {
            is Resultado.Error -> {
                val actual = estado.value
                estado.value = actual.copy(
                    estado = if (pagina == null) ChatUiState.Error else actual.estado,
                    errorActualizacion = resultado.mensaje,
                )
                return null
            }
            is Resultado.Exito -> when (val respuesta = resultado.datos) {
                RespuestaChat.SinAcceso -> {
                    limpiar(sinPermiso = true)
                    return false
                }
                RespuestaChat.Revalidar -> {
                    limpiar(sinPermiso = false)
                    return null
                }
                is RespuestaChat.Datos -> {
                    val recibida = respuesta.valor
                    sinAcceso = false
                    if (recibida.acceso == AccesoChat.BLOQUEADO) {
                        limpiar(sinPermiso = false, conservarBorrador = recibida.esperaConfirmados)
                    } else {
                        recibida.mensajes.forEach { mensajes[it.id] = it }
                        if (despues == null) anterior = recibida.cursorAnterior?.takeIf { recibida.hayMas }
                        if (antes == null && recibida.cursorNuevo != null) nuevo = recibida.cursorNuevo
                    }
                    pagina = recibida.copy(mensajes = emptyList())
                    presentar(recibida, identidad.uid)
                    return despues != null && recibida.hayMas
                }
            }
        }
    }

    private fun presentar(datos: PaginaChat, uid: String) {
        val zonaActual = zona()
        val lista = mensajes.values.sortedWith(compareBy(MensajeChat::fechaHora, MensajeChat::id)).map {
            val local = it.fechaHora.atZone(zonaActual)
            MensajeChatUi(
                it.id, it.nombreAutor, it.texto, local.toLocalTime(), it.autorId == uid,
                local.toLocalDate(), it.autorId, it.autorId == datos.organizadorId,
            )
        }
        val contenido = when (datos.acceso) {
            AccesoChat.BLOQUEADO -> ChatUiState.Bloqueado
            AccesoChat.SOLO_LECTURA -> ChatUiState.SoloLectura(lista)
            AccesoChat.ACTIVO -> if (lista.isEmpty()) ChatUiState.SinMensajes else ChatUiState.Conversacion(lista)
        }
        estado.value = estado.value.copy(
            estado = contenido,
            tituloLobby = datos.tituloLobby,
            confirmados = datos.confirmados,
            minimoConfirmados = datos.minimoConfirmados,
            esperaConfirmados = datos.esperaConfirmados,
            lobbyCancelado = datos.lobbyCancelado,
            hayAnteriores = anterior != null,
            errorActualizacion = null,
        )
    }

    private fun limpiar(sinPermiso: Boolean, conservarBorrador: Boolean = false) {
        val borrador = estado.value.borrador.takeIf { conservarBorrador && !sinPermiso }.orEmpty()
        sinAcceso = sinPermiso
        if (borrador.isEmpty()) pendiente = null
        pagina = null
        anterior = null
        nuevo = null
        mensajes.clear()
        estado.value = if (sinPermiso) ChatPantalla(
            estado = ChatUiState.SinAcceso,
        ) else ChatPantalla(borrador = borrador)
    }

    private fun puedeEnviar() = pagina?.acceso == AccesoChat.ACTIVO
}
