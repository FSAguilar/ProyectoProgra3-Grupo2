package com.example.vamospues.data.remote.vamospues.participaciones

/** Proyección de los POST de participación; la API no devuelve nombre. */
data class ParticipacionDto(
    val lobbyId: String?,
    val usuarioId: String?,
    val fechaUnion: String?,
    val estado: String?,
    val checkInRealizado: Int?,
)

/** Proyección de GET get-participaciones, que sí agrega el nombre visible. */
data class ParticipacionDetalleDto(
    val lobbyId: String?,
    val usuarioId: String?,
    val fechaUnion: String?,
    val estado: String?,
    val checkInRealizado: Int?,
    val nombre: String?,
)

data class CrearParticipacionDto(
    val lobbyId: String,
    val usuarioId: String,
    val codigoInvitacion: String? = null,
)
