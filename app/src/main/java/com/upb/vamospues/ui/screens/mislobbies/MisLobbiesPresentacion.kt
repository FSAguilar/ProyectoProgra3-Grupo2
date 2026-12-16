package com.upb.vamospues.ui.screens.mislobbies

import com.upb.vamospues.model.Lobby
import com.upb.vamospues.model.ResumenLobby
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.enums.EstadoParticipacion
import com.upb.vamospues.model.enums.NivelHabilidad
import com.upb.vamospues.model.estado.Bloqueado
import com.upb.vamospues.model.estado.EstadoLobby
import com.upb.vamospues.model.estado.Finalizado
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Modelo de presentación de Mis lobbies (P-09B.2), independiente de la fuente:
 * - misLobbiesDe(Usuario, List<Lobby>): ruta local actual (Room / FakeData).
 * - misLobbiesDesdeResumenes(String, List<ResumenLobby>): ruta remota; A la conecta al cambiar
 *   LobbiesRepository.observarMisLobbies() (ver docs/api/lecturas-handoff.md).
 * Los datos que la fuente no trae quedan en null y se muestran como "no disponible".
 */

data class MisLobbyItem(
    val id: String,
    val titulo: String,
    val categoriaNombre: String?,
    val fechaHora: LocalDateTime,
    val nombreLugar: String?,
    val cupoMaximo: Int,
    /** Conteo total del servidor o de la instantánea local; null = desconocido, nunca cero. */
    val participantesConfirmados: Int?,
    val nivel: NivelHabilidad?,
    val estado: EstadoLobby,
    /** Participación propia del actor; null en los lobbies que organiza. */
    val estadoParticipacion: EstadoParticipacion?,
    /** Solo true con check-in conocido; get-mis-lobbies no lo expone. */
    val asistio: Boolean = false,
    val cancelado: Boolean = false,
)

internal const val TEXTO_UBICACION_NO_DISPONIBLE_MIS = "Ubicación no disponible"
internal const val TEXTO_CATEGORIA_NO_DISPONIBLE_MIS = "Categoría no disponible"
internal const val TEXTO_CUPOS_NO_DISPONIBLES = "Cupos no disponibles"

private val ESTADOS_PARTICIPACION_HISTORIAL = setOf(EstadoParticipacion.CANCELADA, EstadoParticipacion.RECHAZADA)
private val formatoFechaHistorial = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es"))

/** Historial: lobby finalizado/bloqueado o participación propia cancelada/rechazada. */
internal fun MisLobbyItem.esHistorial(): Boolean =
    estado is Finalizado || estado is Bloqueado || estadoParticipacion in ESTADOS_PARTICIPACION_HISTORIAL

internal fun MisLobbyItem.cuposDisponibles(): Int? =
    participantesConfirmados?.let { (cupoMaximo - it).coerceAtLeast(0) }

internal fun MisLobbyItem.cuposTexto(): String {
    val ocupados = participantesConfirmados ?: return TEXTO_CUPOS_NO_DISPONIBLES
    val etiqueta = when (val disponibles = (cupoMaximo - ocupados).coerceAtLeast(0)) {
        0 -> "Completo"
        1 -> "Queda 1 lugar"
        else -> "Quedan $disponibles lugares"
    }
    return "$etiqueta · $ocupados/$cupoMaximo"
}

/** Progreso 0..1; con conteo desconocido la barra queda vacía y el texto lo aclara. */
internal fun MisLobbyItem.cuposProgreso(): Float =
    (participantesConfirmados ?: 0).toFloat() / cupoMaximo.coerceAtLeast(1)

internal fun MisLobbyItem.subtituloHistorial(): String = buildList {
    add(fechaHora.format(formatoFechaHistorial).trimEnd('.'))
    when (estado) {
        is Finalizado -> add("Finalizado")
        is Bloqueado -> add(if (cancelado) "Cancelado" else "Bloqueado")
        else -> Unit
    }
    when (estadoParticipacion) {
        EstadoParticipacion.CANCELADA -> add("Participación cancelada")
        EstadoParticipacion.RECHAZADA -> add("Solicitud rechazada")
        else -> Unit
    }
    if (asistio) add("Asististe")
}.joinToString(" · ")

// ---------- Ruta local (contrato actual de LobbiesRepository) ----------

internal fun misLobbiesDe(usuario: Usuario, lobbies: List<Lobby>): MisLobbiesUiState.Contenido {
    val unicos = lobbies.distinctBy { it.id }
    val creados = unicos.filter { it.organizador.id == usuario.id }
    val idsCreados = creados.mapTo(mutableSetOf()) { it.id }
    val participaciones = unicos.mapNotNull { lobby ->
        if (lobby.id in idsCreados) return@mapNotNull null
        val propia = lobby.participaciones.firstOrNull { it.participante.id == usuario.id }
            ?: return@mapNotNull null
        lobby.aMisLobbyItem(propia.estado, propia.checkInRealizado)
    }
    return MisLobbiesUiState.Contenido(
        creados = creados.map { it.aMisLobbyItem(estadoParticipacion = null, asistio = false) },
        participaciones = participaciones,
    )
}

private fun Lobby.aMisLobbyItem(estadoParticipacion: EstadoParticipacion?, asistio: Boolean) = MisLobbyItem(
    id = id,
    titulo = titulo,
    categoriaNombre = categoria.nombre,
    fechaHora = fechaHora,
    nombreLugar = ubicacion.nombreLugar,
    cupoMaximo = cupoMaximo,
    participantesConfirmados = cupoMaximo - cuposDisponibles(),
    nivel = nivel,
    estado = estadoActual,
    estadoParticipacion = estadoParticipacion,
    asistio = asistio,
)

// ---------- Ruta remota (get-mis-lobbies -> ResumenLobby) ----------

/**
 * Clasifica por rol: creados si el actor organiza (esOrganizador del servidor, o
 * organizadorId cuando la proyección no lo trae); participaciones si existe estado de
 * participación propio, incluidas CANCELADA y RECHAZADA como historial. No exige la lista
 * completa de participantes ni ubicación.
 */
internal fun misLobbiesDesdeResumenes(
    usuarioId: String,
    resumenes: List<ResumenLobby>,
): MisLobbiesUiState.Contenido {
    val unicos = resumenes.distinctBy { it.id }
    val (creados, otros) = unicos.partition { (it.esOrganizador ?: (it.organizadorId == usuarioId)) }
    return MisLobbiesUiState.Contenido(
        creados = creados.map { it.aMisLobbyItem(estadoParticipacion = null) },
        participaciones = otros
            .filter { it.estadoParticipacion != null }
            .map { it.aMisLobbyItem(it.estadoParticipacion) },
    )
}

private fun ResumenLobby.aMisLobbyItem(estadoParticipacion: EstadoParticipacion?) = MisLobbyItem(
    id = id,
    titulo = titulo,
    categoriaNombre = categoria,
    fechaHora = fechaHora,
    nombreLugar = nombreLugar,
    cupoMaximo = cupoMaximo,
    participantesConfirmados = participantesConfirmados,
    nivel = nivel,
    estado = estado,
    estadoParticipacion = estadoParticipacion,
    asistio = checkInPropio == true,
    cancelado = cancelado,
)
