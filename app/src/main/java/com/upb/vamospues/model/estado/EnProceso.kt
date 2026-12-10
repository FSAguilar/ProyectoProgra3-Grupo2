package com.upb.vamospues.model.estado

import com.upb.vamospues.model.Lobby

class EnProceso : EstadoLobby {
    override fun finalizar(lobby: Lobby) = lobby.cambiarEstado(Finalizado())
}
