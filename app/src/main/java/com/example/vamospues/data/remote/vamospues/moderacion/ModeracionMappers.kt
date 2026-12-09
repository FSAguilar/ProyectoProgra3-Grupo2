package com.example.vamospues.data.remote.vamospues.moderacion

import com.example.vamospues.data.mappers.codigoAEstadoLobby
import com.example.vamospues.data.mappers.codigoANivelHabilidad
import com.example.vamospues.data.mappers.codigoATipoAcceso
import com.example.vamospues.data.mappers.codigoAVisibilidad
import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.ResumenLobby
import com.example.vamospues.model.estado.PendienteModeracion
import java.time.LocalDateTime
import java.time.ZoneId

fun LobbyPendienteDto.aDominio(): DetalleLobbyRemoto {
    val fecha = fechaHora?.let { LocalDateTime.parse(it) } ?: LocalDateTime.now()
    val estadoLobby = estado?.let { codigoAEstadoLobby(it) } ?: PendienteModeracion()
    val resumen = ResumenLobby(
        id = requireNotNull(id),
        titulo = requireNotNull(titulo),
        descripcion = requireNotNull(descripcion),
        fechaHora = fecha,
        cupoMaximo = requireNotNull(cupoMaximo),
        estado = estadoLobby,
        organizadorId = organizadorId,
        categoriaId = categoriaId,
        zona = zonaId?.let { ZoneId.of(it) },
        tipoAcceso = tipoAcceso?.let { codigoATipoAcceso(it) },
        visibilidad = visibilidad?.let { codigoAVisibilidad(it) },
        nivel = nivel?.let { codigoANivelHabilidad(it) },
        categoria = categoria,
        organizador = organizador,
        latitud = latitud,
        longitud = longitud,
        nombreLugar = nombreLugar,
        requiereVerificacionEdad = requiereVerificacionEdad?.let { it == 1 },
    )
    return DetalleLobbyRemoto(
        resumen = resumen,
        direccion = direccion,
        referencia = referencia,
    )
}
