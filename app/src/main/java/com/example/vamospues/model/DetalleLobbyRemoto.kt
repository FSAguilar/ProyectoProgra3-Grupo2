package com.example.vamospues.model

data class DetalleLobbyRemoto(
    val resumen: ResumenLobby,
    val direccion: String? = null,
    val referencia: String? = null,
    // null significa que la lectura de participaciones aún no se ha compuesto.
    val participantesVisibles: List<ParticipanteVisible>? = null,
    val codigoInvitacion: String? = null,
    val karmaOrganizador: Int? = null,
)
