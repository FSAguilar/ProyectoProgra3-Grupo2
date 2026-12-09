package com.example.vamospues.data.mappers

import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.Lobby
import com.example.vamospues.model.ParticipanteVisible
import com.example.vamospues.model.ResumenLobby

/** Proyecta un agregado completo de Room o una fixture de demo. */
internal fun Lobby.aResumenLocal(usuarioId: String? = null): ResumenLobby {
    val propia = participaciones.firstOrNull { it.participante.id == usuarioId }
    return ResumenLobby(
        id = id,
        titulo = titulo,
        descripcion = descripcion,
        fechaHora = fechaHora,
        cupoMaximo = cupoMaximo,
        estado = estadoActual,
        organizadorId = organizador.id,
        categoriaId = categoria.id,
        zona = zona,
        tipoAcceso = tipoAcceso,
        visibilidad = visibilidad,
        nivel = nivel,
        categoria = categoria.nombre,
        organizador = organizador.nombre,
        latitud = ubicacion.latitud,
        longitud = ubicacion.longitud,
        nombreLugar = ubicacion.nombreLugar,
        participantesConfirmados = cupoMaximo - cuposDisponibles(),
        esOrganizador = usuarioId?.let { organizador.id == it },
        estadoParticipacion = propia?.estado,
        requiereVerificacionEdad = categoria.requiereVerificacionEdad,
        usuarioIdConsulta = usuarioId,
        checkInPropio = propia?.checkInRealizado,
    )
}

internal fun Lobby.aDetalleLocal(usuarioId: String?): DetalleLobbyRemoto = DetalleLobbyRemoto(
    resumen = aResumenLocal(usuarioId),
    direccion = ubicacion.direccion,
    referencia = ubicacion.referencia,
    participantesVisibles = participaciones.map {
        ParticipanteVisible(
            lobbyId = id,
            usuarioId = it.participante.id,
            fechaUnion = it.fechaUnion.atZone(zona).toInstant(),
            estado = it.estado,
            checkInRealizado = it.checkInRealizado,
            nombre = it.participante.nombre,
        )
    },
    codigoInvitacion = codigoInvitacion.takeIf { organizador.id == usuarioId && it.isNotBlank() },
    karmaOrganizador = organizador.reputacionKarma,
)
