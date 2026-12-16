package com.upb.vamospues.data.chat

import com.upb.vamospues.model.MensajeChat
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.flow.Flow
import java.time.Instant

const val CHAT_MAXIMO_TEXTO = 2000

data class CursorChat(val fechaHora: Instant, val id: String)

enum class AccesoChat { ACTIVO, SOLO_LECTURA, BLOQUEADO }

data class PaginaChat(
    val acceso: AccesoChat,
    val tituloLobby: String,
    val confirmados: Int,
    val minimoConfirmados: Int,
    val esperaConfirmados: Boolean,
    val mensajes: List<MensajeChat>,
    val cursorAnterior: CursorChat?,
    val cursorNuevo: CursorChat?,
    val hayMas: Boolean,
    val organizadorId: String? = null,
    val lobbyCancelado: Boolean = false,
)

sealed interface RespuestaChat<out T> {
    data class Datos<T>(val valor: T) : RespuestaChat<T>
    data object SinAcceso : RespuestaChat<Nothing>
    data object Revalidar : RespuestaChat<Nothing>
}

interface ChatRepository {
    fun observarSesion(): Flow<UsuarioAutenticado?>
    fun observarInvalidaciones(lobbyId: String): Flow<Unit>
    fun invalidar(lobbyId: String)

    suspend fun obtener(
        sesion: UsuarioAutenticado,
        lobbyId: String,
        antes: CursorChat? = null,
        despues: CursorChat? = null,
    ): Resultado<RespuestaChat<PaginaChat>>

    suspend fun enviar(
        sesion: UsuarioAutenticado,
        lobbyId: String,
        mensajeId: String,
        texto: String,
    ): Resultado<RespuestaChat<MensajeChat>>
}
