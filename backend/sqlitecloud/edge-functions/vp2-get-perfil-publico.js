if (!vp2Id(datos.lobbyId) || !vp2Id(datos.usuarioId)) {
    return vp2Result(400, "MISSING_PARAMS", "Lobby y usuario requeridos");
}
const [lobby] = await connection.sql("SELECT organizadorId FROM lobbies WHERE id = ?", datos.lobbyId);
if (!lobby) return vp2Result(404, "LOBBY_NOT_FOUND", "Lobby inexistente");
if (lobby.organizadorId !== auth.uid || datos.usuarioId === auth.uid) {
    return vp2Result(403, "FORBIDDEN", "Perfil fuera del alcance de este lobby");
}
const [perfil] = await connection.sql(`
    SELECT u.id, u.nombre, u.reputacionKarma, p.estado AS estadoParticipacion,
        (SELECT count(*) FROM lobbies l WHERE l.organizadorId = u.id AND l.estado = 'FINALIZADO') AS lobbiesOrganizados,
        (SELECT count(*) FROM participaciones a JOIN lobbies l ON l.id = a.lobbyId
            WHERE a.usuarioId = u.id AND a.estado = 'CONFIRMADA' AND a.checkInRealizado = 1
            AND l.estado = 'FINALIZADO') AS actividadesCompletadas
    FROM usuarios u JOIN participaciones p ON p.usuarioId = u.id
    WHERE u.id = ? AND p.lobbyId = ? AND p.estado IN ('PENDIENTE','CONFIRMADA','RECHAZADA','CANCELADA')
`, datos.usuarioId, datos.lobbyId);
if (!perfil) return vp2Result(404, "USER_NOT_FOUND", "Perfil no disponible en este lobby");
return vp2Result(200, "OK", "Perfil consultado", perfil);
