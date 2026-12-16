if (!vp2Id(datos.id)) return vp2Result(400, "MISSING_PARAMS", "Lobby requerido");
const [lobby] = await connection.sql("SELECT organizadorId, estado, canceladoEn FROM lobbies WHERE id = ?", datos.id);
if (!lobby) return vp2Result(404, "LOBBY_NOT_FOUND", "Lobby inexistente");
if (lobby.organizadorId !== auth.uid) return vp2Result(403, "FORBIDDEN", "Solo el organizador puede cancelar");
if (lobby.canceladoEn || !["PENDIENTE_MODERACION", "ACTIVO", "LLENO", "EN_PROCESO"].includes(lobby.estado)) {
    return vp2Result(409, "INVALID_STATE", "El estado del lobby no permite cancelarlo");
}
const [cancelado] = await connection.sql(
    "UPDATE lobbies SET estado = 'BLOQUEADO', canceladoEn = ? WHERE id = ? RETURNING id, estado, canceladoEn",
    new Date().toISOString(), datos.id,
);
return vp2Result(200, "UPDATED", "Lobby cancelado", cancelado);
