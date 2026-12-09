package com.upb.vamospues.data.lobbies

import com.upb.vamospues.model.Administrador
import com.upb.vamospues.model.Usuario

class AutoridadModeracionPorRol(
    private val idsRevisoresAutorizados: Set<String> = setOf("admin"),
) : AutoridadModeracionLocal {
    override fun puedeRevisar(usuario: Usuario): Boolean =
        usuario is Administrador || usuario.id in idsRevisoresAutorizados
}
