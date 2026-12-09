package com.example.vamospues.ui.screens.detalle

import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.Lobby
import com.example.vamospues.model.Usuario
import com.example.vamospues.model.enums.EstadoCuenta
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.model.estado.Bloqueado
import com.example.vamospues.model.estado.EnProceso
import com.example.vamospues.model.estado.Finalizado
import com.example.vamospues.model.estado.Lleno
import com.example.vamospues.model.estado.PendienteModeracion
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Acción contextual del botón inferior del detalle (una por variante del Figma). */
enum class AccionDetalle(val etiqueta: String) {
    UNIRME("Unirme"),
    SOLICITAR("Solicitar"),
    PENDIENTE("Pendiente"),
    CUPO_LLENO("Cupo lleno"),
    CHECK_IN("Check-in"),
    EN_PROCESO("En proceso"),
    FINALIZADO("Finalizado"),
    BLOQUEADO("Bloqueado"),
    EN_REVISION("En revisión"),
}

/** Datos de presentación de solo lectura derivados de un [Lobby]. */
data class ParticipanteUi(val nombre: String, val estadoTexto: String)

data class DetalleLobbyUi(
    val id: String,
    val titulo: String,
    val resumen: String,
    val esPrivado: Boolean,
    val requiereAprobacion: Boolean,
    val organizador: String,
    val karmaOrganizador: Int?,
    val nombreLugar: String,
    val direccion: String,
    val referencia: String,
    val confirmados: Int,
    val cupoMaximo: Int,
    val participantes: List<ParticipanteUi>?,
    val nombreUsuarioActual: String,
) {
    val cuposDisponibles: Int get() = (cupoMaximo - confirmados).coerceAtLeast(0)
}

sealed interface DetalleUiState {
    data object Cargando : DetalleUiState
    data class Error(val noEncontrado: Boolean = false, val mensaje: String? = null) : DetalleUiState
    data class Contenido(
        val lobby: DetalleLobbyUi,
        val accion: AccionDetalle,
        val checkInDisponibleHoy: Boolean = true,
        val accionPermitida: Boolean = true,
        val motivoRestriccion: String? = null,
        val lobbyPersistido: DetalleLobbyRemoto? = null,
        val usuarioActualId: String? = null,
    ) : DetalleUiState
}

private const val TextoConfirmado = "Confirmado"
private const val TextoPendiente = "Pendiente"

fun textoEstadoParticipacion(estado: EstadoParticipacion): String = when (estado) {
    EstadoParticipacion.CONFIRMADA -> TextoConfirmado
    EstadoParticipacion.PENDIENTE -> TextoPendiente
    EstadoParticipacion.RECHAZADA -> "Rechazado"
    EstadoParticipacion.CANCELADA -> "Cancelado"
}

/** Construye la vista del lobby sin modificar el dominio. */
fun detalleLobbyUi(lobby: Lobby, usuario: Usuario, hoy: LocalDate): DetalleLobbyUi {
    val nivel = lobby.nivel.name.lowercase().replaceFirstChar { it.uppercase() }
    return DetalleLobbyUi(
        id = lobby.id,
        titulo = lobby.titulo,
        resumen = "${textoFecha(lobby.fechaHora, hoy)} · ${lobby.categoria.nombre} · $nivel",
        esPrivado = !lobby.esPublico(),
        requiereAprobacion = lobby.tipoAcceso == TipoAcceso.CON_APROBACION,
        organizador = lobby.organizador.nombre,
        karmaOrganizador = lobby.organizador.reputacionKarma,
        nombreLugar = lobby.ubicacion.nombreLugar,
        direccion = lobby.ubicacion.direccion,
        referencia = lobby.ubicacion.referencia,
        confirmados = lobby.cupoMaximo - lobby.cuposDisponibles(),
        cupoMaximo = lobby.cupoMaximo,
        participantes = lobby.participaciones.map {
            ParticipanteUi(it.participante.nombre, textoEstadoParticipacion(it.estado))
        },
        nombreUsuarioActual = usuario.nombre,
    )
}

/**
 * Variante del botón principal según el estado del lobby y la relación del usuario con él.
 * La validación de fecha y ubicación del check-in se complementa en el ViewModel / CheckIn.
 */
fun accionPorDefecto(lobby: Lobby, usuario: Usuario): AccionDetalle {
    val participacion = lobby.participaciones.firstOrNull { it.participante.id == usuario.id }
    val confirmado = lobby.organizador.id == usuario.id ||
        participacion?.estado == EstadoParticipacion.CONFIRMADA
    return when (lobby.estadoActual) {
        is PendienteModeracion -> AccionDetalle.EN_REVISION
        is Bloqueado -> AccionDetalle.BLOQUEADO
        is Finalizado -> AccionDetalle.FINALIZADO
        is EnProceso -> AccionDetalle.EN_PROCESO
        is Lleno -> if (confirmado) AccionDetalle.CHECK_IN else AccionDetalle.CUPO_LLENO
        is Activo -> when {
            participacion?.estado == EstadoParticipacion.PENDIENTE -> AccionDetalle.PENDIENTE
            confirmado -> AccionDetalle.CHECK_IN
            lobby.cuposDisponibles() == 0 -> AccionDetalle.CUPO_LLENO
            lobby.tipoAcceso == TipoAcceso.CON_APROBACION || !lobby.esPublico() -> AccionDetalle.SOLICITAR
            else -> AccionDetalle.UNIRME
        }
    }
}

fun esDiaDelEvento(lobby: Lobby, fechaActual: LocalDate): Boolean =
    lobby.fechaHora.toLocalDate() == fechaActual

fun validarElegibilidadAccion(
    lobby: Lobby,
    usuario: Usuario,
    fechaActual: LocalDate,
): String? {
    if (usuario.estado != EstadoCuenta.ACTIVA) {
        return "Tu cuenta no está activa para realizar esta acción."
    }
    val participacion = lobby.participaciones.firstOrNull { it.participante.id == usuario.id }
    val accion = accionPorDefecto(lobby, usuario)
    return when (accion) {
        AccionDetalle.UNIRME, AccionDetalle.SOLICITAR -> when {
            lobby.categoria.requiereVerificacionEdad -> "Esta categoría requiere verificación de edad."
            participacion?.estado == EstadoParticipacion.RECHAZADA ->
                "Tu solicitud para este lobby fue rechazada."
            lobby.fechaHora.toLocalDate().isBefore(fechaActual) ->
                "La fecha del lobby ya pasó."
            else -> null
        }
        AccionDetalle.CHECK_IN -> when {
            !esDiaDelEvento(lobby, fechaActual) ->
                "El check-in solo está disponible el día del evento."
            participacion?.checkInRealizado == true ->
                "Ya registraste tu asistencia."
            else -> null
        }
        else -> null
    }
}

/** Participantes mostrados como extracto: tres filas, o la solicitud propia en la variante Pendiente. */
fun participantesVisibles(lobby: DetalleLobbyUi, accion: AccionDetalle): List<ParticipanteUi> {
    val lista = lobby.participantes ?: return emptyList()
    if (accion != AccionDetalle.PENDIENTE) return lista.take(3)

    val confirmados = lista.filter { it.estadoTexto == TextoConfirmado }
    val solicitudPropia = lista.firstOrNull {
        it.nombre == lobby.nombreUsuarioActual && it.estadoTexto == TextoPendiente
    }
    return confirmados.take(2) + listOfNotNull(solicitudPropia)
}

internal fun mensajeListadoParticipantes(lobby: DetalleLobbyUi): String? = when {
    lobby.participantes == null -> "Lista de participantes no disponible."
    lobby.participantes.isEmpty() -> "No hay participantes visibles."
    else -> null
}

private val formatoHora = DateTimeFormatter.ofPattern("HH:mm")
private val formatoFecha = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.forLanguageTag("es"))

fun textoFecha(fechaHora: LocalDateTime, hoy: LocalDate): String = when (fechaHora.toLocalDate()) {
    hoy -> "Hoy, ${fechaHora.format(formatoHora)}"
    hoy.plusDays(1) -> "Mañana, ${fechaHora.format(formatoHora)}"
    else -> fechaHora.format(formatoFecha).replaceFirstChar { it.uppercase() }
}
