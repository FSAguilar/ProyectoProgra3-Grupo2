package com.upb.vamospues.ui.navigation

import android.net.Uri

object Rutas {
    const val EXPLORAR = "explorar"
    const val MIS_LOBBIES = "misLobbies"
    const val CHAT = "chat"
    const val PERFIL = "perfil"
    const val CREAR_LOBBY = "crearLobby"
    const val ADMIN = "admin"

    const val ARG_LOBBY_ID = "lobbyId"
    const val ARG_ESTADO = "estado"
    const val CHAT_LOBBY = "chat/{$ARG_LOBBY_ID}"
    const val ARG_EDITAR = "editar"
    const val DETALLE = "detalle/{$ARG_LOBBY_ID}?editar={$ARG_EDITAR}"
    const val CHECKIN = "checkin/{$ARG_LOBBY_ID}"
    const val MODERACION = "moderacion/{$ARG_LOBBY_ID}"

    fun chat(lobbyId: String): String = "chat/${Uri.encode(lobbyId)}"

    fun detalle(lobbyId: String, editar: Boolean = false): String =
        "detalle/${Uri.encode(lobbyId)}" + if (editar) "?editar=true" else ""

    fun checkin(lobbyId: String): String = "checkin/${Uri.encode(lobbyId)}"

    fun moderacion(estado: String): String = "moderacion/${Uri.encode(estado)}"
}

