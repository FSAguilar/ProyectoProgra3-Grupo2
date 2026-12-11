package com.upb.vamospues.model.estado

import com.upb.vamospues.model.Lobby
import com.upb.vamospues.model.Participacion
import com.upb.vamospues.model.Usuario

class Activo : EstadoLobby {
    override fun agregarParticipante(lobby: Lobby, usuario: Usuario): Participacion =
        lobby.registrarParticipante(usuario)

    override fun iniciar(lobby: Lobby) = lobby.cambiarEstado(EnProceso())
    override fun bloquear(lobby: Lobby) = lobby.cambiarEstado(Bloqueado())
}
