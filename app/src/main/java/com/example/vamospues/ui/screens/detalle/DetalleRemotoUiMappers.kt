package com.example.vamospues.ui.screens.detalle

import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.model.estado.Bloqueado
import com.example.vamospues.model.estado.EnProceso
import com.example.vamospues.model.estado.Finalizado
import com.example.vamospues.model.estado.Lleno
import com.example.vamospues.model.estado.PendienteModeracion
import java.time.LocalDate

fun detalleLobbyUi(
    detalle: DetalleLobbyRemoto,
    nombreUsuarioActual: String,
    hoy: LocalDate,
): DetalleLobbyUi {
    val resumen = detalle.resumen
    val nivel = resumen.nivel?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Nivel no disponible"
    val categoriaNombre = resumen.categoria ?: "Categoría no disponible"
    val confirmados = requireNotNull(resumen.participantesConfirmados)
    return DetalleLobbyUi(
        id = resumen.id,
        titulo = resumen.titulo,
        resumen = "${textoFecha(resumen.fechaHora, hoy)} · $categoriaNombre · $nivel",
        esPrivado = resumen.visibilidad == Visibilidad.PRIVADO,
        requiereAprobacion = resumen.tipoAcceso == TipoAcceso.CON_APROBACION,
        organizador = resumen.organizador ?: "Organizador",
        karmaOrganizador = detalle.karmaOrganizador,
        nombreLugar = resumen.nombreLugar ?: "Ubicación no disponible",
        direccion = detalle.direccion ?: "",
        referencia = detalle.referencia ?: "",
        confirmados = confirmados,
        cupoMaximo = resumen.cupoMaximo,
        participantes = detalle.participantesVisibles?.map {
            ParticipanteUi(it.nombre ?: "Participante", textoEstadoParticipacion(it.estado))
        } ?: emptyList(),
        nombreUsuarioActual = nombreUsuarioActual,
    )
}

fun accionPorDefecto(detalle: DetalleLobbyRemoto, usuarioId: String): AccionDetalle {
    val resumen = detalle.resumen
    val participacionPropia = detalle.participantesVisibles?.firstOrNull { it.usuarioId == usuarioId }
    val estadoPropio = resumen.estadoParticipacion ?: participacionPropia?.estado
    val esOrganizador = resumen.esOrganizador == true || resumen.organizadorId == usuarioId
    val confirmado = esOrganizador || estadoPropio == EstadoParticipacion.CONFIRMADA

    return when (resumen.estado) {
        is PendienteModeracion -> AccionDetalle.EN_REVISION
        is Bloqueado -> AccionDetalle.BLOQUEADO
        is Finalizado -> AccionDetalle.FINALIZADO
        is EnProceso -> AccionDetalle.EN_PROCESO
        is Lleno -> if (confirmado) AccionDetalle.CHECK_IN else AccionDetalle.CUPO_LLENO
        is Activo -> when {
            estadoPropio == EstadoParticipacion.PENDIENTE -> AccionDetalle.PENDIENTE
            confirmado -> AccionDetalle.CHECK_IN
            resumen.cuposDisponibles() == 0 -> AccionDetalle.CUPO_LLENO
            resumen.tipoAcceso == TipoAcceso.CON_APROBACION || resumen.visibilidad == Visibilidad.PRIVADO -> AccionDetalle.SOLICITAR
            else -> AccionDetalle.UNIRME
        }
    }
}

fun validarElegibilidadAccion(
    detalle: DetalleLobbyRemoto,
    usuarioId: String,
    usuarioActivo: Boolean,
    fechaActual: LocalDate,
): String? {
    if (!usuarioActivo) {
        return "Tu cuenta no está activa para realizar esta acción."
    }
    val resumen = detalle.resumen
    val participacionPropia = detalle.participantesVisibles?.firstOrNull { it.usuarioId == usuarioId }
    val estadoPropio = resumen.estadoParticipacion ?: participacionPropia?.estado
    val accion = accionPorDefecto(detalle, usuarioId)

    return when (accion) {
        AccionDetalle.UNIRME, AccionDetalle.SOLICITAR -> when {
            resumen.requiereVerificacionEdad == true ->
                "Esta categoría requiere verificación de edad."
            estadoPropio == EstadoParticipacion.RECHAZADA ->
                "Tu solicitud para este lobby fue rechazada."
            resumen.fechaHora.toLocalDate().isBefore(fechaActual) ->
                "La fecha del lobby ya pasó."
            else -> null
        }
        AccionDetalle.CHECK_IN -> when {
            resumen.fechaHora.toLocalDate() != fechaActual ->
                "El check-in solo está disponible el día del evento."
            participacionPropia?.checkInRealizado == true ->
                "Ya registraste tu asistencia."
            else -> null
        }
        else -> null
    }
}
