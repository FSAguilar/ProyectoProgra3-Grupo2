package com.example.vamospues.data.lobbies

import com.example.vamospues.model.Ubicacion
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import java.time.LocalDateTime
import java.time.ZoneId

data class SolicitudCrearLobby(
    val titulo: String,
    val descripcion: String,
    val fechaHora: LocalDateTime,
    val zona: ZoneId = ZoneId.of("America/La_Paz"),
    val cupoMaximo: Int,
    val tipoAcceso: TipoAcceso,
    val visibilidad: Visibilidad,
    val categoriaId: String,
    val ubicacion: Ubicacion,
    val nivel: NivelHabilidad,
)
