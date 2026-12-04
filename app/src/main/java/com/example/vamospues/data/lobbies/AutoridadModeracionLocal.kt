package com.example.vamospues.data.lobbies

import com.example.vamospues.model.Usuario

interface AutoridadModeracionLocal {
    fun puedeRevisar(usuario: Usuario): Boolean
}
