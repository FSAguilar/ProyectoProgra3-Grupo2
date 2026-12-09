package com.example.vamospues.model

import com.example.vamospues.model.enums.EstadoParticipacion
import java.time.Instant

data class ParticipanteVisible(
    val lobbyId: String,
    val usuarioId: String,
    val fechaUnion: Instant,
    val estado: EstadoParticipacion,
    val checkInRealizado: Boolean,
    val nombre: String? = null,
)
