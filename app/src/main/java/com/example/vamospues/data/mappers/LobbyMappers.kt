package com.example.vamospues.data.mappers

import com.example.vamospues.data.local.lobby.CategoriaEntity
import com.example.vamospues.data.local.lobby.LobbyConRelaciones
import com.example.vamospues.data.local.lobby.LobbyEntity
import com.example.vamospues.data.local.lobby.ParticipacionEntity
import com.example.vamospues.data.local.lobby.UsuarioEntity
import com.example.vamospues.model.Categoria
import com.example.vamospues.model.Lobby
import com.example.vamospues.model.Participacion
import com.example.vamospues.model.Usuario
import com.example.vamospues.model.enums.EstadoCuenta
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.model.estado.Bloqueado
import com.example.vamospues.model.estado.EnProceso
import com.example.vamospues.model.estado.EstadoLobby
import com.example.vamospues.model.estado.Finalizado
import com.example.vamospues.model.estado.Lleno
import com.example.vamospues.model.estado.PendienteModeracion
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object CodigosEstado {
    const val ZONA_BOLIVIA = "America/La_Paz"

    const val LOBBY_PENDIENTE_MODERACION = "PENDIENTE_MODERACION"
    const val LOBBY_ACTIVO = "ACTIVO"
    const val LOBBY_LLENO = "LLENO"
    const val LOBBY_EN_PROCESO = "EN_PROCESO"
    const val LOBBY_FINALIZADO = "FINALIZADO"
    const val LOBBY_BLOQUEADO = "BLOQUEADO"
}

fun EstadoCuenta.aCodigo(): String = when (this) {
    EstadoCuenta.ACTIVA -> "ACTIVA"
    EstadoCuenta.SUSPENDIDA -> "SUSPENDIDA"
    EstadoCuenta.BANEADA -> "BANEADA"
}

fun codigoAEstadoCuenta(codigo: String): EstadoCuenta = when (codigo) {
    "ACTIVA" -> EstadoCuenta.ACTIVA
    "SUSPENDIDA" -> EstadoCuenta.SUSPENDIDA
    "BANEADA" -> EstadoCuenta.BANEADA
    else -> throw IllegalArgumentException("Código de EstadoCuenta desconocido: $codigo")
}

fun EstadoParticipacion.aCodigo(): String = when (this) {
    EstadoParticipacion.PENDIENTE -> "PENDIENTE"
    EstadoParticipacion.CONFIRMADA -> "CONFIRMADA"
    EstadoParticipacion.RECHAZADA -> "RECHAZADA"
    EstadoParticipacion.CANCELADA -> "CANCELADA"
}

fun codigoAEstadoParticipacion(codigo: String): EstadoParticipacion = when (codigo) {
    "PENDIENTE" -> EstadoParticipacion.PENDIENTE
    "CONFIRMADA" -> EstadoParticipacion.CONFIRMADA
    "RECHAZADA" -> EstadoParticipacion.RECHAZADA
    "CANCELADA" -> EstadoParticipacion.CANCELADA
    else -> throw IllegalArgumentException("Código de EstadoParticipacion desconocido: $codigo")
}

fun TipoAcceso.aCodigo(): String = when (this) {
    TipoAcceso.AUTOMATICO -> "AUTOMATICO"
    TipoAcceso.CON_APROBACION -> "CON_APROBACION"
}

fun codigoATipoAcceso(codigo: String): TipoAcceso = when (codigo) {
    "AUTOMATICO" -> TipoAcceso.AUTOMATICO
    "CON_APROBACION" -> TipoAcceso.CON_APROBACION
    else -> throw IllegalArgumentException("Código de TipoAcceso desconocido: $codigo")
}

fun Visibilidad.aCodigo(): String = when (this) {
    Visibilidad.PUBLICO -> "PUBLICO"
    Visibilidad.PRIVADO -> "PRIVADO"
}

fun codigoAVisibilidad(codigo: String): Visibilidad = when (codigo) {
    "PUBLICO" -> Visibilidad.PUBLICO
    "PRIVADO" -> Visibilidad.PRIVADO
    else -> throw IllegalArgumentException("Código de Visibilidad desconocido: $codigo")
}

fun NivelHabilidad.aCodigo(): String = when (this) {
    NivelHabilidad.PRINCIPIANTE -> "PRINCIPIANTE"
    NivelHabilidad.AVANZADO -> "AVANZADO"
}

fun codigoANivelHabilidad(codigo: String): NivelHabilidad = when (codigo) {
    "PRINCIPIANTE" -> NivelHabilidad.PRINCIPIANTE
    "AVANZADO" -> NivelHabilidad.AVANZADO
    else -> throw IllegalArgumentException("Código de NivelHabilidad desconocido: $codigo")
}

fun EstadoLobby.aCodigo(): String = when (this) {
    is PendienteModeracion -> CodigosEstado.LOBBY_PENDIENTE_MODERACION
    is Activo -> CodigosEstado.LOBBY_ACTIVO
    is Lleno -> CodigosEstado.LOBBY_LLENO
    is EnProceso -> CodigosEstado.LOBBY_EN_PROCESO
    is Finalizado -> CodigosEstado.LOBBY_FINALIZADO
    is Bloqueado -> CodigosEstado.LOBBY_BLOQUEADO
}

fun codigoAEstadoLobby(codigo: String): EstadoLobby = when (codigo) {
    CodigosEstado.LOBBY_PENDIENTE_MODERACION -> PendienteModeracion()
    CodigosEstado.LOBBY_ACTIVO -> Activo()
    CodigosEstado.LOBBY_LLENO -> Lleno()
    CodigosEstado.LOBBY_EN_PROCESO -> EnProceso()
    CodigosEstado.LOBBY_FINALIZADO -> Finalizado()
    CodigosEstado.LOBBY_BLOQUEADO -> Bloqueado()
    else -> throw IllegalArgumentException("Código de EstadoLobby desconocido: $codigo")
}

fun Usuario.aEntity(): UsuarioEntity = UsuarioEntity(
    id = id,
    nombre = nombre,
    email = email,
    reputacionKarma = reputacionKarma,
    estado = estado.aCodigo(),
)

fun UsuarioEntity.aDominio(): Usuario = Usuario(
    id = id,
    nombre = nombre,
    email = email,
    reputacionKarma = reputacionKarma,
    estado = codigoAEstadoCuenta(estado),
)

fun Categoria.aEntity(): CategoriaEntity = CategoriaEntity(
    id = id,
    nombre = nombre,
    requiereVerificacionEdad = requiereVerificacionEdad,
)

fun CategoriaEntity.aDominio(): Categoria = Categoria(
    id = id,
    nombre = nombre,
    requiereVerificacionEdad = requiereVerificacionEdad,
)

fun Lobby.aEntity(zona: ZoneId = ZoneId.of(CodigosEstado.ZONA_BOLIVIA)): LobbyEntity = LobbyEntity(
    id = id,
    organizadorId = organizador.id,
    categoriaId = categoria.id,
    titulo = titulo,
    descripcion = descripcion,
    fechaHora = fechaHora.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
    zonaId = zona.id,
    cupoMaximo = cupoMaximo,
    tipoAcceso = tipoAcceso.aCodigo(),
    visibilidad = visibilidad.aCodigo(),
    codigoInvitacion = if (visibilidad == Visibilidad.PRIVADO) codigoInvitacion else "",
    nivel = nivel.aCodigo(),
    estado = estadoActual.aCodigo(),
    latitud = ubicacion.latitud,
    longitud = ubicacion.longitud,
    nombreLugar = ubicacion.nombreLugar,
    direccion = ubicacion.direccion,
    referencia = ubicacion.referencia,
)

fun Participacion.aEntity(
    lobbyId: String,
    zonaEvento: ZoneId = ZoneId.of(CodigosEstado.ZONA_BOLIVIA),
): ParticipacionEntity = ParticipacionEntity(
    lobbyId = lobbyId,
    usuarioId = participante.id,
    fechaUnion = fechaUnion.atZone(zonaEvento).toInstant().toString(),
    estado = estado.aCodigo(),
    checkInRealizado = checkInRealizado,
)

internal fun validarCoordenadas(latitud: Double, longitud: Double) {
    require(latitud.isFinite() && latitud in -90.0..90.0) {
        "Latitud fuera de rango: $latitud"
    }
    require(longitud.isFinite() && longitud in -180.0..180.0) {
        "Longitud fuera de rango: $longitud"
    }
}

/**
 * Fábrica controlada de rehidratación desde Room hacia los modelos de dominio.
 */
internal object LobbyRehidratacionFactory {
    fun rehidratarSnapshot(
        relaciones: List<LobbyConRelaciones>,
        actorId: String? = null,
    ): List<Lobby> {
        val usuariosPorId = mutableMapOf<String, Usuario>()
        val categoriasPorId = mutableMapOf<String, Categoria>()
        val idsLobbies = mutableSetOf<String>()

        return relaciones.map { relacion ->
            check(idsLobbies.add(relacion.lobby.id)) {
                "Lobby duplicado en instantánea: ${relacion.lobby.id}"
            }
            rehidratarUno(
                relacion = relacion,
                usuariosPorId = usuariosPorId,
                categoriasPorId = categoriasPorId,
                actorId = actorId,
            )
        }
    }

    fun rehidratarLobby(
        relacion: LobbyConRelaciones,
        actorId: String? = null,
    ): Lobby {
        return rehidratarUno(
            relacion = relacion,
            usuariosPorId = mutableMapOf(),
            categoriasPorId = mutableMapOf(),
            actorId = actorId,
        )
    }

    private fun rehidratarUno(
        relacion: LobbyConRelaciones,
        usuariosPorId: MutableMap<String, Usuario>,
        categoriasPorId: MutableMap<String, Categoria>,
        actorId: String?,
    ): Lobby {
        val lobbyEntity = relacion.lobby
        check(lobbyEntity.cupoMaximo > 0) {
            "El cupo máximo del lobby ${lobbyEntity.id} debe ser positivo."
        }
        check(relacion.organizador.id == lobbyEntity.organizadorId) {
            "El organizador ${relacion.organizador.id} no coincide con organizadorId=${lobbyEntity.organizadorId}."
        }
        check(relacion.categoria.id == lobbyEntity.categoriaId) {
            "La categoría ${relacion.categoria.id} no coincide con categoriaId=${lobbyEntity.categoriaId}."
        }
        validarCoordenadas(lobbyEntity.latitud, lobbyEntity.longitud)

        val zona = ZoneId.of(lobbyEntity.zonaId)
        val fechaEvento = LocalDateTime.parse(lobbyEntity.fechaHora, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
        val estadoLobby = codigoAEstadoLobby(lobbyEntity.estado)
        val visibilidad = codigoAVisibilidad(lobbyEntity.visibilidad)
        val tipoAcceso = codigoATipoAcceso(lobbyEntity.tipoAcceso)
        val nivel = codigoANivelHabilidad(lobbyEntity.nivel)

        val organizador = usuariosPorId.getOrPut(relacion.organizador.id) {
            relacion.organizador.aDominio()
        }
        val categoria = categoriasPorId.getOrPut(relacion.categoria.id) {
            relacion.categoria.aDominio()
        }

        val esOrganizador = actorId != null && actorId == lobbyEntity.organizadorId
        val codigoVisible = if (visibilidad == Visibilidad.PRIVADO && esOrganizador) {
            lobbyEntity.codigoInvitacion
        } else {
            ""
        }

        val lobby = Lobby(
            id = lobbyEntity.id,
            titulo = lobbyEntity.titulo,
            descripcion = lobbyEntity.descripcion,
            fechaHora = fechaEvento,
            zona = zona,
            cupoMaximo = lobbyEntity.cupoMaximo,
            tipoAcceso = tipoAcceso,
            visibilidad = visibilidad,
            codigoInvitacion = codigoVisible,
            categoria = categoria,
            latitud = lobbyEntity.latitud,
            longitud = lobbyEntity.longitud,
            nombreLugar = lobbyEntity.nombreLugar,
            direccion = lobbyEntity.direccion,
            referencia = lobbyEntity.referencia,
            nivel = nivel,
            organizador = organizador,
        )

        val participacionesDominio = relacion.participaciones.map { item ->
            check(item.participacion.lobbyId == lobbyEntity.id) {
                "Participación inconsistente: lobbyId=${item.participacion.lobbyId} != ${lobbyEntity.id}"
            }
            check(item.participacion.usuarioId == item.usuario.id) {
                "Participación inconsistente: usuarioId=${item.participacion.usuarioId} != ${item.usuario.id}"
            }
            val participante = usuariosPorId.getOrPut(item.usuario.id) {
                item.usuario.aDominio()
            }
            val fechaUnion = Instant.parse(item.participacion.fechaUnion)
                .atZone(zona)
                .toLocalDateTime()
            Participacion(
                participante = participante,
                fechaUnion = fechaUnion,
                estado = codigoAEstadoParticipacion(item.participacion.estado),
                checkInRealizado = item.participacion.checkInRealizado,
                lobby = lobby,
            )
        }

        lobby.restaurarDesdePersistencia(
            estadoRestaurado = estadoLobby,
            participacionesRestauradas = participacionesDominio,
        )
        organizador.registrarLobbyCreado(lobby)
        participacionesDominio.forEach { participacion ->
            participacion.participante.registrarParticipacion(participacion)
        }

        return lobby
    }
}

internal fun LobbyConRelaciones.aDominio(actorId: String? = null): Lobby =
    LobbyRehidratacionFactory.rehidratarLobby(this, actorId)

internal fun List<LobbyConRelaciones>.aDominio(actorId: String? = null): List<Lobby> =
    LobbyRehidratacionFactory.rehidratarSnapshot(this, actorId)
