const motivos = ["ACTIVIDAD_PELIGROSA", "ACOSO", "CONTENIDO_INAPROPIADO", "OTRO"];
const detalle = datos.detalle === undefined || datos.detalle === "" ? null : vp2Text(datos.detalle, 500);
if (!vp2Id(datos.contenidoId) || !["LOBBY", "MENSAJE"].includes(datos.tipo) ||
    !motivos.includes(datos.motivo) || (datos.detalle !== undefined && datos.detalle !== "" && !detalle)) {
    return vp2Result(400, "INVALID_DATA", "Revisa el contenido, el motivo y el detalle del reporte");
}
let contenido;
if (datos.tipo === "MENSAJE") {
    [contenido] = await connection.sql(`
        SELECT m.lobbyId, l.titulo AS referencia, m.texto AS evidencia
        FROM mensajes m JOIN lobbies l ON l.id = m.lobbyId WHERE m.id = ?
    `, datos.contenidoId);
    if (!contenido) return vp2Result(404, "MESSAGE_NOT_FOUND", "Mensaje inexistente");
    const acceso = await chatAcceso(contenido.lobbyId, auth.uid);
    if (acceso.error) return acceso.error;
    if (acceso.acceso === "BLOQUEADO") return vp2Result(403, "FORBIDDEN", "El contenido del chat no está disponible");
} else {
    [contenido] = await connection.sql(`
        SELECT l.id AS lobbyId, l.titulo AS referencia, l.descripcion AS evidencia
        FROM lobbies l WHERE l.id = ? AND (
            l.organizadorId = ? OR
            (l.visibilidad = 'PUBLICO' AND l.estado NOT IN ('PENDIENTE_MODERACION','BLOQUEADO')) OR
            EXISTS(SELECT 1 FROM participaciones p WHERE p.lobbyId = l.id AND p.usuarioId = ?
                AND p.estado IN ('PENDIENTE','CONFIRMADA') AND (l.estado NOT IN ('PENDIENTE_MODERACION','BLOQUEADO')
                    OR (l.canceladoEn IS NOT NULL AND p.estado = 'CONFIRMADA')))
        )
    `, datos.contenidoId, auth.uid, auth.uid);
    if (!contenido) return vp2Result(404, "LOBBY_NOT_FOUND", "Lobby no disponible");
}
const [duplicado] = await connection.sql(
    "SELECT 1 AS existe FROM reportes WHERE denuncianteId = ? AND tipo = ? AND contenidoId = ?",
    auth.uid, datos.tipo, datos.contenidoId,
);
if (duplicado) return vp2Result(409, "ALREADY_EXISTS", "Ya reportaste este contenido");
const ahora = Date.now();
const [recientes] = await connection.sql(
    "SELECT count(*) AS total FROM reportes WHERE denuncianteId = ? AND creadoEn > ?",
    auth.uid, new Date(ahora - 3600_000).toISOString(),
);
if (recientes.total >= 10) return vp2Result(429, "RATE_LIMITED", "Espera antes de enviar otro reporte");
const [{ id }] = await connection.sql("SELECT lower(hex(randomblob(16))) AS id");
await connection.sql(`
    INSERT INTO reportes(id, denuncianteId, tipo, contenidoId, lobbyId, referencia, evidencia, motivo, detalle, creadoEn)
    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
`, id, auth.uid, datos.tipo, datos.contenidoId, contenido.lobbyId, contenido.referencia,
    contenido.evidencia ? [...contenido.evidencia].slice(0, 2000).join("") : null, datos.motivo, detalle, new Date(ahora).toISOString());
return vp2Result(201, "CREATED", "Reporte enviado", { id, estado: "PENDIENTE" });
