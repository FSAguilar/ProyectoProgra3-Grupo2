package com.upb.vamospues.model

import java.time.Instant

data class MensajeChat(
    val id: String,
    val lobbyId: String,
    val autorId: String,
    val nombreAutor: String,
    val texto: String,
    val fechaHora: Instant,
)
