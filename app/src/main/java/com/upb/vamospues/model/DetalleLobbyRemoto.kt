package com.upb.vamospues.model

data class DetalleLobbyRemoto(
    val resumen: ResumenLobby,
    val direccion: String? = null,
    val referencia: String? = null,
    // null indica un listado no disponible; una lista vacía indica que la consulta no devolvió filas.
    val participantesVisibles: List<ParticipanteVisible>? = null,
    val codigoInvitacion: String? = null,
    val karmaOrganizador: Int? = null,
    val sinDependencias: Boolean? = null,
    val motivoRechazo: String? = null,
)
