package com.example.vamospues.data.lobbies

import com.example.vamospues.model.Administrador
import com.example.vamospues.model.Usuario

class AutoridadModeracionPorRol(
    private val idsRevisoresAutorizados: Set<String> = setOf("admin"),
) : AutoridadModeracionLocal {
    override fun puedeRevisar(usuario: Usuario): Boolean =
        usuario is Administrador || usuario.id in idsRevisoresAutorizados
}
