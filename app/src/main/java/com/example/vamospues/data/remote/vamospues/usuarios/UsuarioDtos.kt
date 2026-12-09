package com.example.vamospues.data.remote.vamospues.usuarios

data class UsuarioDto(
    val id: String?,
    val nombre: String?,
    val reputacionKarma: Int?,
    val estado: String?,
)

data class CrearUsuarioDto(val id: String, val nombre: String, val email: String)

data class ActualizarUsuarioDto(val nombre: String, val email: String)
