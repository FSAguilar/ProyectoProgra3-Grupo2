package com.upb.vamospues.data.remote.vamospues.lobbies.read

/*
 * Un DTO por proyección de OpenAPI 0.3.0; no hay un DTO universal con valores por defecto.
 * Todos los campos son anulables porque Gson no garantiza los requeridos: el mapper
 * (data/mappers/LobbyRemoteMappers.kt) valida los obligatorios de cada proyección.
 * `fechaHora` es fecha y hora local sin offset; `zonaId` acompaña a las proyecciones que la incluyen.
 */

/** `Lobby`: GET `get-lobbies` (listado administrativo, incluye pendientes). */
data class LobbyDto(
    val id: String?,
    val organizadorId: String?,
    val categoriaId: String?,
    val titulo: String?,
    val descripcion: String?,
    val fechaHora: String?,
    val zonaId: String?,
    val cupoMaximo: Int?,
    val tipoAcceso: String?,
    val visibilidad: String?,
    val nivel: String?,
    val estado: String?,
)

/** `LobbyDetalle`: GET `get-lobby?id&usuarioId`. No incluye código de invitación. */
data class LobbyDetalleDto(
    val id: String?,
    val organizadorId: String?,
    val categoriaId: String?,
    val titulo: String?,
    val descripcion: String?,
    val fechaHora: String?,
    val zonaId: String?,
    val cupoMaximo: Int?,
    val tipoAcceso: String?,
    val visibilidad: String?,
    val nivel: String?,
    val estado: String?,
    val latitud: Double?,
    val longitud: Double?,
    val nombreLugar: String?,
    val direccion: String?,
    val referencia: String?,
    val categoria: String?,
    val organizador: String?,
    val participantesConfirmados: Int?,
    @com.google.gson.annotations.SerializedName("canceladoEn") val canceladoEn: String? = null,
    @com.google.gson.annotations.SerializedName("sinDependencias") val sinDependencias: Int? = null,
    @com.google.gson.annotations.SerializedName("motivoRechazo") val motivoRechazo: String? = null,
)

/** `LobbyCategoria`: GET `get-lobbies-categoria?categoriaId`. Sin organizador, zona ni ubicación. */
data class LobbyCategoriaDto(
    val id: String?,
    val titulo: String?,
    val descripcion: String?,
    val categoriaId: String?,
    val fechaHora: String?,
    val cupoMaximo: Int?,
    val estado: String?,
    val participantesConfirmados: Int?,
)

/** `LobbyAdministrativo`: GET `get-lobbies-detalle` (JOIN reducido; no usar para Explorar). */
data class LobbyAdministrativoDto(
    val id: String?,
    val titulo: String?,
    val descripcion: String?,
    val fechaHora: String?,
    val cupoMaximo: Int?,
    val estado: String?,
    val categoria: String?,
    val organizador: String?,
)

/** `LobbyPublico`: GET `get-lobbies-publicos-activos`. Ubicación básica, sin dirección ni referencia. */
data class LobbyPublicoDto(
    val id: String?,
    val organizadorId: String?,
    val categoriaId: String?,
    val titulo: String?,
    val descripcion: String?,
    val fechaHora: String?,
    val zonaId: String?,
    val cupoMaximo: Int?,
    val tipoAcceso: String?,
    val visibilidad: String?,
    val nivel: String?,
    val estado: String?,
    val latitud: Double?,
    val longitud: Double?,
    val nombreLugar: String?,
    val categoria: String?,
    val organizador: String?,
    val participantesConfirmados: Int?,
)

/**
 * `MisLobby`: GET `get-mis-lobbies?usuarioId`. Sin ubicación. `esOrganizador` es 0/1 y
 * `estadoParticipacion` es la participación del actor o `null`.
 */
data class MisLobbyDto(
    val id: String?,
    val organizadorId: String?,
    val categoriaId: String?,
    val titulo: String?,
    val descripcion: String?,
    val fechaHora: String?,
    val zonaId: String?,
    val cupoMaximo: Int?,
    val tipoAcceso: String?,
    val visibilidad: String?,
    val nivel: String?,
    val estado: String?,
    val categoria: String?,
    val organizador: String?,
    val esOrganizador: Int?,
    val estadoParticipacion: String?,
    val participantesConfirmados: Int?,
    @com.google.gson.annotations.SerializedName("canceladoEn") val canceladoEn: String? = null,
)
