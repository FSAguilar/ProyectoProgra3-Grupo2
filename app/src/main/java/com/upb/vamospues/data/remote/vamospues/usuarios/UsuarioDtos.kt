package com.upb.vamospues.data.remote.vamospues.usuarios

data class MiPerfilDto(
    val id: String?,
    val nombre: String?,
    val email: String?,
    val reputacionKarma: Int?,
    val estado: String?,
    val rol: String?,
)

data class CrearPerfilDatosDto(
    val nombre: String,
)

data class ActualizarPerfilDatosDto(
    val nombre: String,
)

data class UsuarioDto(
    val id: String?,
    val nombre: String?,
    val reputacionKarma: Int?,
    val estado: String?,
)

data class CrearUsuarioDto(val id: String, val nombre: String, val email: String)

data class ActualizarUsuarioDto(val nombre: String, val email: String)
