package com.upb.vamospues.data.mappers

import com.upb.vamospues.data.remote.vamospues.lobbies.read.LobbyAdministrativoDto
import com.upb.vamospues.data.remote.vamospues.lobbies.read.LobbyCategoriaDto
import com.upb.vamospues.data.remote.vamospues.lobbies.read.LobbyDetalleDto
import com.upb.vamospues.data.remote.vamospues.lobbies.read.LobbyDto
import com.upb.vamospues.data.remote.vamospues.lobbies.read.LobbyPublicoDto
import com.upb.vamospues.data.remote.vamospues.lobbies.read.MisLobbyDto
import com.upb.vamospues.model.DetalleLobbyRemoto
import com.upb.vamospues.model.ResumenLobby
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/*
 * DTO de lectura (B) -> modelos de lectura compartidos (A).
 *
 * Cada proyección rellena solo los campos que el endpoint devuelve; el resto queda en null.
 * Un campo requerido ausente o inválido lanza IllegalArgumentException / DateTimeException,
 * que LobbyLecturasRemotas convierte en error de contrato. Nunca se fabrican ubicaciones,
 * conteos, estados ni nombres.
 */

private fun <T : Any> T?.requerido(campo: String): T =
    requireNotNull(this) { "Campo requerido ausente: $campo" }

private fun fechaRemota(valor: String?): LocalDateTime =
    LocalDateTime.parse(valor.requerido("fechaHora"), DateTimeFormatter.ISO_LOCAL_DATE_TIME)

private fun zonaRemota(valor: String?): ZoneId = ZoneId.of(valor.requerido("zonaId"))

private fun cupoRemoto(valor: Int?): Int {
    val cupo = valor.requerido("cupoMaximo")
    require(cupo >= 1) { "cupoMaximo debe ser positivo: $cupo" }
    return cupo
}

/** El conteo es el total del servidor; se valida entre 0 y el cupo, nunca se estima. */
private fun conteoRemoto(valor: Int?, cupoMaximo: Int): Int {
    val conteo = valor.requerido("participantesConfirmados")
    require(conteo in 0..cupoMaximo) {
        "participantesConfirmados fuera de rango: $conteo (cupo $cupoMaximo)"
    }
    return conteo
}

private fun coordenadasRemotas(latitud: Double?, longitud: Double?): Pair<Double, Double> {
    val lat = latitud.requerido("latitud")
    val lon = longitud.requerido("longitud")
    validarCoordenadas(lat, lon)
    return lat to lon
}

/** GET `get-lobbies` (administrativo). Sin ubicación, nombres ni conteo. */
fun LobbyDto.aResumen(): ResumenLobby = ResumenLobby(
    id = id.requerido("id"),
    titulo = titulo.requerido("titulo"),
    descripcion = descripcion.requerido("descripcion"),
    fechaHora = fechaRemota(fechaHora),
    cupoMaximo = cupoRemoto(cupoMaximo),
    estado = codigoAEstadoLobby(estado.requerido("estado")),
    organizadorId = organizadorId.requerido("organizadorId"),
    categoriaId = categoriaId.requerido("categoriaId"),
    zona = zonaRemota(zonaId),
    tipoAcceso = codigoATipoAcceso(tipoAcceso.requerido("tipoAcceso")),
    visibilidad = codigoAVisibilidad(visibilidad.requerido("visibilidad")),
    nivel = codigoANivelHabilidad(nivel.requerido("nivel")),
)

/** GET `get-lobbies-categoria`. Con conteo; sin organizador, zona ni ubicación. */
fun LobbyCategoriaDto.aResumen(): ResumenLobby {
    val cupo = cupoRemoto(cupoMaximo)
    return ResumenLobby(
        id = id.requerido("id"),
        titulo = titulo.requerido("titulo"),
        descripcion = descripcion.requerido("descripcion"),
        fechaHora = fechaRemota(fechaHora),
        cupoMaximo = cupo,
        estado = codigoAEstadoLobby(estado.requerido("estado")),
        categoriaId = categoriaId.requerido("categoriaId"),
        participantesConfirmados = conteoRemoto(participantesConfirmados, cupo),
    )
}

/** GET `get-lobbies-detalle` (administrativo). Solo nombres de categoría y organizador. */
fun LobbyAdministrativoDto.aResumen(): ResumenLobby = ResumenLobby(
    id = id.requerido("id"),
    titulo = titulo.requerido("titulo"),
    descripcion = descripcion.requerido("descripcion"),
    fechaHora = fechaRemota(fechaHora),
    cupoMaximo = cupoRemoto(cupoMaximo),
    estado = codigoAEstadoLobby(estado.requerido("estado")),
    categoria = categoria.requerido("categoria"),
    organizador = organizador.requerido("organizador"),
)

/** GET `get-lobbies-publicos-activos`. Ubicación básica y conteo total. */
fun LobbyPublicoDto.aResumen(): ResumenLobby {
    val cupo = cupoRemoto(cupoMaximo)
    val (lat, lon) = coordenadasRemotas(latitud, longitud)
    return ResumenLobby(
        id = id.requerido("id"),
        titulo = titulo.requerido("titulo"),
        descripcion = descripcion.requerido("descripcion"),
        fechaHora = fechaRemota(fechaHora),
        cupoMaximo = cupo,
        estado = codigoAEstadoLobby(estado.requerido("estado")),
        organizadorId = organizadorId.requerido("organizadorId"),
        categoriaId = categoriaId.requerido("categoriaId"),
        zona = zonaRemota(zonaId),
        tipoAcceso = codigoATipoAcceso(tipoAcceso.requerido("tipoAcceso")),
        visibilidad = codigoAVisibilidad(visibilidad.requerido("visibilidad")),
        nivel = codigoANivelHabilidad(nivel.requerido("nivel")),
        categoria = categoria.requerido("categoria"),
        organizador = organizador.requerido("organizador"),
        latitud = lat,
        longitud = lon,
        nombreLugar = nombreLugar.requerido("nombreLugar"),
        participantesConfirmados = conteoRemoto(participantesConfirmados, cupo),
    )
}

/**
 * GET `get-mis-lobbies?usuarioId`. Sin ubicación. `esOrganizador` debe coincidir con
 * `organizadorId == usuarioId` y cada fila debe relacionarse con el actor
 * (organizador o con participación propia, incluida CANCELADA/RECHAZADA).
 */
fun MisLobbyDto.aResumen(usuarioId: String): ResumenLobby {
    val cupo = cupoRemoto(cupoMaximo)
    val organizadorRemoto = organizadorId.requerido("organizadorId")
    val organiza = banderaRemotaABoolean(esOrganizador, "esOrganizador")
    require(organiza == (organizadorRemoto == usuarioId)) {
        "esOrganizador no coincide con organizadorId para el actor consultado"
    }
    val participacion = estadoParticipacion?.let(::codigoAEstadoParticipacion)
    require(organiza || participacion != null) {
        "Fila de get-mis-lobbies sin relación con el actor consultado"
    }
    return ResumenLobby(
        id = id.requerido("id"),
        titulo = titulo.requerido("titulo"),
        descripcion = descripcion.requerido("descripcion"),
        fechaHora = fechaRemota(fechaHora),
        cupoMaximo = cupo,
        estado = codigoAEstadoLobby(estado.requerido("estado")),
        organizadorId = organizadorRemoto,
        categoriaId = categoriaId.requerido("categoriaId"),
        zona = zonaRemota(zonaId),
        tipoAcceso = codigoATipoAcceso(tipoAcceso.requerido("tipoAcceso")),
        visibilidad = codigoAVisibilidad(visibilidad.requerido("visibilidad")),
        nivel = codigoANivelHabilidad(nivel.requerido("nivel")),
        categoria = categoria.requerido("categoria"),
        organizador = organizador.requerido("organizador"),
        participantesConfirmados = conteoRemoto(participantesConfirmados, cupo),
        esOrganizador = organiza,
        estadoParticipacion = participacion,
        cancelado = canceladoEn != null,
    )
}

/**
 * GET `get-lobby?id&usuarioId` -> proyección base de detalle para C.
 * `participantesVisibles` queda en null: C compone la lista de D. La API no devuelve
 * `codigoInvitacion`. `direccion` y `referencia` se conservan tal cual (pueden venir vacías).
 */
fun LobbyDetalleDto.aDetalle(usuarioId: String): DetalleLobbyRemoto {
    val cupo = cupoRemoto(cupoMaximo)
    val organizadorRemoto = organizadorId.requerido("organizadorId")
    val (lat, lon) = coordenadasRemotas(latitud, longitud)
    val resumen = ResumenLobby(
        id = id.requerido("id"),
        titulo = titulo.requerido("titulo"),
        descripcion = descripcion.requerido("descripcion"),
        fechaHora = fechaRemota(fechaHora),
        cupoMaximo = cupo,
        estado = codigoAEstadoLobby(estado.requerido("estado")),
        organizadorId = organizadorRemoto,
        categoriaId = categoriaId.requerido("categoriaId"),
        zona = zonaRemota(zonaId),
        tipoAcceso = codigoATipoAcceso(tipoAcceso.requerido("tipoAcceso")),
        visibilidad = codigoAVisibilidad(visibilidad.requerido("visibilidad")),
        nivel = codigoANivelHabilidad(nivel.requerido("nivel")),
        categoria = categoria.requerido("categoria"),
        organizador = organizador.requerido("organizador"),
        latitud = lat,
        longitud = lon,
        nombreLugar = nombreLugar.requerido("nombreLugar"),
        participantesConfirmados = conteoRemoto(participantesConfirmados, cupo),
        // Derivado de datos reales: organizadorId del payload y el actor de la consulta.
        esOrganizador = organizadorRemoto == usuarioId,
        cancelado = canceladoEn != null,
    )
    return DetalleLobbyRemoto(
        resumen = resumen,
        direccion = direccion,
        referencia = referencia,
        participantesVisibles = null,
        sinDependencias = sinDependencias?.let { banderaRemotaABoolean(it, "sinDependencias") },
        motivoRechazo = motivoRechazo,
    )
}
