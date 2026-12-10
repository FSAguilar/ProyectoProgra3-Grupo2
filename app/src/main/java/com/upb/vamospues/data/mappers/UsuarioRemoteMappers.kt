package com.upb.vamospues.data.mappers

import com.upb.vamospues.data.remote.vamospues.usuarios.UsuarioDto
import com.upb.vamospues.model.Usuario

fun UsuarioDto.aDominio(): Usuario = Usuario(
    id = requireNotNull(id),
    nombre = requireNotNull(nombre),
    // El dominio usa la cadena vacía para representar un correo no disponible.
    email = "",
    reputacionKarma = requireNotNull(reputacionKarma),
    estado = codigoAEstadoCuenta(requireNotNull(estado)),
)
