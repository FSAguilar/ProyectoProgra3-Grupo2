if (!vp2Id(datos.id)) return vp2Result(400, "MISSING_PARAMS", "Lobby requerido");
const [lobby] = await connection.sql("SELECT organizadorId, estado FROM lobbies WHERE id = ?", datos.id);
if (!lobby) return vp2Result(404, "LOBBY_NOT_FOUND", "Lobby inexistente");
if (lobby.organizadorId !== auth.uid) return vp2Result(403, "FORBIDDEN", "Solo el organizador puede eliminar");
if (!["PENDIENTE_MODERACION", "ACTIVO", "LLENO"].includes(lobby.estado)) {
    return vp2Result(409, "INVALID_STATE", "El estado del lobby no permite eliminarlo");
}
const [dependencias] = await connection.sql(`SELECT
    EXISTS(SELECT 1 FROM participaciones WHERE lobbyId = ?) OR
    EXISTS(SELECT 1 FROM mensajes WHERE lobbyId = ?) OR
    EXISTS(SELECT 1 FROM reportes WHERE lobbyId = ?) AS existen`, datos.id, datos.id, datos.id);
if (dependencias.existen) return vp2Result(409, "HAS_DEPENDENCIES", "Cancela el lobby para conservar su historial");
const [eliminado] = await connection.sql("DELETE FROM lobbies WHERE id = ? RETURNING id,titulo", datos.id);
return vp2Result(200, "DELETED", "Lobby eliminado", eliminado);
