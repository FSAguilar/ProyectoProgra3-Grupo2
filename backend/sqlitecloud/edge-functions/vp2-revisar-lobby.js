if (!vp2Id(datos.id)) return vp2Result(400, "MISSING_PARAMS", "Lobby requerido");
if (typeof datos.aprobar !== "boolean") return vp2Result(400, "INVALID_DATA", "Decisión requerida");
const motivo = datos.aprobar ? null : vp2Text(datos.motivo, 500);
const [lobby] = await connection.sql(`
    SELECT l.estado, l.cupoMaximo,
        (SELECT COUNT(*) FROM participaciones p
         WHERE p.lobbyId = l.id AND p.estado = 'CONFIRMADA') AS confirmados
    FROM lobbies l WHERE l.id = ?
`, datos.id);
if (!lobby) return vp2Result(404, "LOBBY_NOT_FOUND", "Lobby inexistente");
if (lobby.estado !== "PENDIENTE_MODERACION") {
    return vp2Result(409, "INVALID_STATE", "El lobby ya no está pendiente de revisión");
}
if (!datos.aprobar && !motivo) return vp2Result(400, "INVALID_DATA", "Escribe un motivo de 1 a 500 caracteres");
const nuevoEstado = datos.aprobar ? (lobby.confirmados >= lobby.cupoMaximo ? "LLENO" : "ACTIVO") : "BLOQUEADO";
const [resultado] = await connection.sql(`
    UPDATE lobbies SET estado = ?, motivoRechazo = ?
    WHERE id = ? AND estado = 'PENDIENTE_MODERACION'
    RETURNING id, titulo, estado
`, nuevoEstado, motivo, datos.id);
if (!resultado) throw new Error("Revisión inconsistente");
return vp2Result(200, "UPDATED", datos.aprobar ? "Lobby aprobado" : "Lobby rechazado", resultado);
