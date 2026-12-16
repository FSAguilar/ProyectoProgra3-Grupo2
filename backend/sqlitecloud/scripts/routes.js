const lobbyFields = [
    "categoriaId", "titulo", "descripcion", "fechaHora", "zonaId", "cupoMaximo",
    "tipoAcceso", "visibilidad", "nivel", "latitud", "longitud", "nombreLugar",
    "direccion", "referencia",
];
const reviewers = ["REVISOR", "ADMINISTRADOR"];
const admins = ["ADMINISTRADOR"];

module.exports = {
    "vp2-get-mensajes": { source: true, chat: true, fields: ["lobbyId", "limit", "antes", "despues"] },
    "vp2-enviar-mensaje": { source: true, chat: true, write: true, fields: ["lobbyId", "mensajeId", "texto"] },
    "vp2-me": { source: true, profileAccess: true },
    "vp2-crear-mi-perfil": { source: true, write: true, profileAccess: true, fields: ["nombre"] },
    "vp2-actualizar-mi-perfil": { source: true, write: true, fields: ["nombre"] },
    "vp2-get-categorias": {},
    "vp2-get-categoria": { fields: ["id"] },
    "vp2-get-lobbies-publicos-activos": {},
    "vp2-get-lobbies-categoria": { fields: ["categoriaId"] },
    "vp2-get-lobby": { fields: ["id"], actorParam: true },
    "vp2-get-mis-lobbies": { actorParam: true },
    "vp2-get-lobbies-detalle": { roles: admins },
    "vp2-get-lobbies-pendientes": { source: true, actorParam: true, roles: reviewers },
    "vp2-get-participaciones": { fields: ["lobbyId"], actorParam: true },
    "vp2-crear-lobby": { write: true, fields: lobbyFields, actorField: "organizadorId" },
    "vp2-actualizar-lobby": { write: true, fields: ["id", ...lobbyFields], actorParam: true, partialLobby: true },
    "vp2-eliminar-lobby": { write: true, fields: ["id"], actorParam: true },
    "vp2-crear-participacion": { write: true, fields: ["lobbyId", "codigoInvitacion"], actorField: "usuarioId" },
    "vp2-actualizar-participacion": { write: true, fields: ["lobbyId"], actorParam: true },
    "vp2-eliminar-participacion": { write: true, fields: ["lobbyId"], actorParam: true },
    "vp2-resolver-solicitud": { write: true, fields: ["lobbyId", "participanteId", "aprobar"], actorParam: true },
    "vp2-revisar-lobby": { source: true, write: true, fields: ["id", "aprobar"], actorParam: true, roles: reviewers },
    "vp2-crear-categoria": { write: true, fields: ["id", "nombre", "requiereVerificacionEdad"], roles: admins },
    "vp2-actualizar-categoria": { write: true, fields: ["id", "nombre", "requiereVerificacionEdad"], roles: admins },
    "vp2-eliminar-categoria": { write: true, fields: ["id"], roles: admins },
};
