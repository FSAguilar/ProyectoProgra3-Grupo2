package com.upb.vamospues.data.lobbies

import com.upb.vamospues.model.Usuario

interface AutoridadModeracionLocal {
    fun puedeRevisar(usuario: Usuario): Boolean
}
