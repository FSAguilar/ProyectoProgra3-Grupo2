package com.example.vamospues.data.mappers

import com.example.vamospues.data.remote.vamospues.usuarios.UsuarioDto
import com.example.vamospues.model.Usuario

fun UsuarioDto.aDominio(): Usuario = Usuario(
    id = requireNotNull(id),
    nombre = requireNotNull(nombre),
    // El dominio usa la cadena vacía para representar un correo no disponible.
    email = "",
    reputacionKarma = requireNotNull(reputacionKarma),
    estado = codigoAEstadoCuenta(requireNotNull(estado)),
)
