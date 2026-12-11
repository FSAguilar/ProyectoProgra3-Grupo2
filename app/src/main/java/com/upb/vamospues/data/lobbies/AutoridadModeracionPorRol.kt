package com.upb.vamospues.data.lobbies

import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.RolUsuario

class AutoridadModeracionPorRol : AutoridadModeracionLocal {
    override fun puedeRevisar(usuario: Usuario): Boolean =
        (usuario.rol == RolUsuario.REVISOR || usuario.rol == RolUsuario.ADMINISTRADOR) &&
            usuario.estado == EstadoCuenta.ACTIVA
}
