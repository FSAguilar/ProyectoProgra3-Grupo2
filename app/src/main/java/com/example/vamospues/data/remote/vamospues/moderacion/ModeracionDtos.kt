package com.example.vamospues.data.remote.vamospues.moderacion

data class LobbyPendienteDto(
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
    val requiereVerificacionEdad: Int?,
)

data class LobbyRevisadoDto(
    val id: String?,
    val titulo: String?,
    val estado: String?,
)
