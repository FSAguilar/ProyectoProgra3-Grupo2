package com.upb.vamospues.data.mappers

import com.upb.vamospues.data.auth.PerfilPrivado
import com.upb.vamospues.data.remote.vamospues.usuarios.MiPerfilDto
import com.upb.vamospues.data.remote.vamospues.usuarios.UsuarioDto
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.model.enums.RolUsuario

fun RolUsuario.aCodigo(): String = when (this) {
    RolUsuario.USUARIO -> "USUARIO"
    RolUsuario.REVISOR -> "REVISOR"
    RolUsuario.ADMINISTRADOR -> "ADMINISTRADOR"
}

fun codigoARolUsuario(codigo: String): RolUsuario = when (codigo) {
    "USUARIO" -> RolUsuario.USUARIO
    "REVISOR" -> RolUsuario.REVISOR
    "ADMINISTRADOR" -> RolUsuario.ADMINISTRADOR
    else -> throw IllegalArgumentException("Código de RolUsuario desconocido: $codigo")
}

fun MiPerfilDto.aPerfilPrivado(identidad: UsuarioAutenticado): PerfilPrivado {
    val idValido = requireNotNull(id).takeIf { it.isNotBlank() && it == identidad.uid }
        ?: throw IllegalArgumentException("El ID del perfil no coincide con la identidad solicitante.")
    val nombreValido = requireNotNull(nombre).takeIf { it.isNotBlank() }
        ?: throw IllegalArgumentException("Nombre de perfil inválido.")
    val emailValido = requireNotNull(email).takeIf { it.isNotBlank() }
        ?: throw IllegalArgumentException("Email de perfil inválido.")
    val karma = requireNotNull(reputacionKarma)
    val estadoValido = codigoAEstadoCuenta(requireNotNull(estado))
    val rolValido = codigoARolUsuario(requireNotNull(rol))

    return PerfilPrivado(
        id = idValido,
        nombre = nombreValido,
        email = emailValido,
        reputacionKarma = karma,
        estado = estadoValido,
        rol = rolValido,
    )
}

fun UsuarioDto.aDominio(): Usuario = Usuario(
    id = requireNotNull(id),
    nombre = requireNotNull(nombre),
    // El dominio usa la cadena vacía para representar un correo no disponible.
    email = "",
    reputacionKarma = requireNotNull(reputacionKarma),
    estado = codigoAEstadoCuenta(requireNotNull(estado)),
)
