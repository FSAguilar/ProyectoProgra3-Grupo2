package com.upb.vamospues.model.estado

import com.upb.vamospues.model.Lobby

class Lleno : EstadoLobby {
    override fun iniciar(lobby: Lobby) = lobby.cambiarEstado(EnProceso())
}
