package com.upb.vamospues.data.remote.vamospues.chat

import com.upb.vamospues.data.chat.AccesoChat
import com.upb.vamospues.data.chat.CHAT_MAXIMO_TEXTO
import com.upb.vamospues.data.chat.CursorChat
import com.upb.vamospues.data.chat.PaginaChat
import com.upb.vamospues.model.MensajeChat
import java.time.Instant
import java.time.format.DateTimeFormatterBuilder

private val formatoCursor = DateTimeFormatterBuilder().appendInstant(3).toFormatter()
internal val ordenChat = compareBy(MensajeChat::fechaHora, MensajeChat::id)

internal fun CursorChat.aDto() = CursorChatDto(formatoCursor.format(fechaHora), id)

private fun String?.requerido(): String = requireNotNull(this).also { require(it.isNotBlank()) }

private fun CursorChatDto.aModelo() = CursorChat(Instant.parse(fechaHora.requerido()), id.requerido())

internal fun MensajeChatDto.aModelo(lobby: String): MensajeChat {
    val contenido = texto.requerido()
    require(lobbyId == lobby && contenido.codePointCount(0, contenido.length) <= CHAT_MAXIMO_TEXTO)
    return MensajeChat(
        id.requerido(), lobby, autorId.requerido(), nombreAutor.requerido(), contenido,
        Instant.parse(fechaHora.requerido()),
    )
}

internal fun PaginaChatDto.aModelo(lobby: String): PaginaChat {
    val permiso = AccesoChat.valueOf(acceso.requerido())
    val lista = requireNotNull(mensajes).map { requireNotNull(it).aModelo(lobby) }
    val anteriores = cursorAnterior?.aModelo()
    val nuevos = cursorNuevo?.aModelo()
    val mas = requireNotNull(hayMas)
    require(lista.size <= 100 && lista.zipWithNext().all { (a, b) -> ordenChat.compare(a, b) < 0 })
    require(lista.firstOrNull()?.let { CursorChat(it.fechaHora, it.id) } == anteriores)
    require(lista.lastOrNull()?.let { CursorChat(it.fechaHora, it.id) } == nuevos)
    require(!mas || lista.isNotEmpty())
    require(permiso != AccesoChat.BLOQUEADO || lista.isEmpty())
    return PaginaChat(
        permiso, tituloLobby.requerido(), requireNotNull(confirmados).also { require(it >= 0) },
        requireNotNull(minimoConfirmados).also { require(it > 0) },
        motivoBloqueo == "MINIMO", lista, anteriores, nuevos, mas,
        organizadorId?.requerido(), motivoBloqueo == "CANCELADO",
    )
}
