package com.upb.vamospues.data.remote.vamospues.chat

import com.google.gson.annotations.SerializedName

internal data class ObtenerMensajesDto(
    @SerializedName("lobbyId") val lobbyId: String,
    @SerializedName("antes") val antes: CursorChatDto?,
    @SerializedName("despues") val despues: CursorChatDto?,
)

internal data class EnviarMensajeDto(
    @SerializedName("lobbyId") val lobbyId: String,
    @SerializedName("mensajeId") val mensajeId: String,
    @SerializedName("texto") val texto: String,
)

internal data class CursorChatDto(
    @SerializedName("fechaHora") val fechaHora: String?,
    @SerializedName("id") val id: String?,
)

internal data class MensajeChatDto(
    @SerializedName("id") val id: String?,
    @SerializedName("lobbyId") val lobbyId: String?,
    @SerializedName("autorId") val autorId: String?,
    @SerializedName("nombreAutor") val nombreAutor: String?,
    @SerializedName("texto") val texto: String?,
    @SerializedName("fechaHora") val fechaHora: String?,
)

internal data class PaginaChatDto(
    @SerializedName("acceso") val acceso: String?,
    @SerializedName("tituloLobby") val tituloLobby: String?,
    @SerializedName("confirmados") val confirmados: Int?,
    @SerializedName("minimoConfirmados") val minimoConfirmados: Int?,
    @SerializedName("motivoBloqueo") val motivoBloqueo: String?,
    @SerializedName("mensajes") val mensajes: List<MensajeChatDto?>?,
    @SerializedName("cursorAnterior") val cursorAnterior: CursorChatDto?,
    @SerializedName("cursorNuevo") val cursorNuevo: CursorChatDto?,
    @SerializedName("hayMas") val hayMas: Boolean?,
    @SerializedName("organizadorId") val organizadorId: String? = null,
)
