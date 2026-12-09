package com.example.vamospues.model

import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.model.estado.EstadoLobby
import java.time.LocalDateTime
import java.time.ZoneId

data class ResumenLobby(
    val id: String,
    val titulo: String,
    val descripcion: String,
    val fechaHora: LocalDateTime,
    val cupoMaximo: Int,
    val estado: EstadoLobby,
    val organizadorId: String? = null,
    val categoriaId: String? = null,
    val zona: ZoneId? = null,
    val tipoAcceso: TipoAcceso? = null,
    val visibilidad: Visibilidad? = null,
    val nivel: NivelHabilidad? = null,
    val categoria: String? = null,
    val organizador: String? = null,
    val latitud: Double? = null,
    val longitud: Double? = null,
    val nombreLugar: String? = null,
    val participantesConfirmados: Int? = null,
    val esOrganizador: Boolean? = null,
    val estadoParticipacion: EstadoParticipacion? = null,
    val requiereVerificacionEdad: Boolean? = null,
    val usuarioIdConsulta: String? = null,
    val checkInPropio: Boolean? = null,
) {
    /** Cupos según el conteo total del servidor, cuando la consulta lo incluye. */
    fun cuposDisponibles(): Int? =
        participantesConfirmados?.let { (cupoMaximo - it).coerceAtLeast(0) }
}
