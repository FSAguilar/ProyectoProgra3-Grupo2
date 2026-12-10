package com.upb.vamospues.data.remote.vamospues.moderacion

import com.upb.vamospues.data.mappers.codigoAEstadoLobby
import com.upb.vamospues.data.mappers.codigoANivelHabilidad
import com.upb.vamospues.data.mappers.codigoATipoAcceso
import com.upb.vamospues.data.mappers.codigoAVisibilidad
import com.upb.vamospues.model.DetalleLobbyRemoto
import com.upb.vamospues.model.ResumenLobby
import java.time.LocalDateTime
import java.time.ZoneId

fun LobbyPendienteDto.aDominio(): DetalleLobbyRemoto {
    val fecha = LocalDateTime.parse(requireNotNull(fechaHora))
    val estadoLobby = codigoAEstadoLobby(requireNotNull(estado))
    val banderaEdad = requireNotNull(requiereVerificacionEdad)
    require(banderaEdad in 0..1)
    val resumen = ResumenLobby(
        id = requireNotNull(id).also { require(it.isNotBlank()) },
        titulo = requireNotNull(titulo),
        descripcion = requireNotNull(descripcion),
        fechaHora = fecha,
        cupoMaximo = requireNotNull(cupoMaximo).also { require(it > 0) },
        estado = estadoLobby,
        organizadorId = requireNotNull(organizadorId),
        categoriaId = requireNotNull(categoriaId),
        zona = ZoneId.of(requireNotNull(zonaId)),
        tipoAcceso = codigoATipoAcceso(requireNotNull(tipoAcceso)),
        visibilidad = codigoAVisibilidad(requireNotNull(visibilidad)),
        nivel = codigoANivelHabilidad(requireNotNull(nivel)),
        categoria = requireNotNull(categoria),
        organizador = requireNotNull(organizador),
        latitud = requireNotNull(latitud),
        longitud = requireNotNull(longitud),
        nombreLugar = requireNotNull(nombreLugar),
        requiereVerificacionEdad = banderaEdad == 1,
    )
    return DetalleLobbyRemoto(
        resumen = resumen,
        direccion = direccion,
        referencia = referencia,
    )
}
