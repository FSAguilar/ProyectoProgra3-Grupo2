package com.upb.vamospues.model.estado

import com.upb.vamospues.model.Lobby

class PendienteModeracion : EstadoLobby {
    override fun bloquear(lobby: Lobby) = lobby.cambiarEstado(Bloqueado())
}
