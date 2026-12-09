package com.example.vamospues.data.remote.vamospues.lobbies.write

data class CrearLobbyDto(
    val organizadorId: String,
    val categoriaId: String,
    val titulo: String,
    val descripcion: String,
    val fechaHora: String,
    val zonaId: String = "America/La_Paz",
    val cupoMaximo: Int,
    val tipoAcceso: String,
    val visibilidad: String,
    val nivel: String,
    val latitud: Double,
    val longitud: Double,
    val nombreLugar: String,
    val direccion: String? = null,
    val referencia: String? = null,
)

data class LobbyCreadoDto(
    val id: String?,
    val titulo: String?,
    val tipoAcceso: String?,
    val visibilidad: String?,
    val nivel: String?,
    val estado: String?,
)

data class ActualizarLobbyDto(
    val categoriaId: String,
    val titulo: String,
    val descripcion: String,
    val fechaHora: String,
    val zonaId: String = "America/La_Paz",
    val cupoMaximo: Int,
    val tipoAcceso: String,
    val visibilidad: String,
    val nivel: String,
    val latitud: Double,
    val longitud: Double,
    val nombreLugar: String,
    val direccion: String? = null,
    val referencia: String? = null,
)

data class LobbyActualizadoDto(
    val id: String?,
    val titulo: String?,
    val descripcion: String?,
    val cupoMaximo: Int?,
    val tipoAcceso: String?,
    val visibilidad: String?,
    val nivel: String?,
    val estado: String?,
)

data class LobbyEliminadoDto(
    val id: String?,
    val titulo: String?,
)
