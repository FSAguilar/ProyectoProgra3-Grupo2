
function ok(code, message, payload) {
    return {
        status: code === "CREATED" ? 201 : 200,
        data: {
            success: true,
            code,
            message,
            payload
        }
    };
}

function fail(code, message) {
    const statuses = {
        MISSING_PARAMS: 400,
        INVALID_DATA: 400,

        FORBIDDEN: 403,
        USER_INACTIVE: 403,
        INVALID_INVITATION: 403,
        AGE_VERIFICATION_REQUIRED: 403,

        USER_NOT_FOUND: 404,
        CATEGORY_NOT_FOUND: 404,
        LOBBY_NOT_FOUND: 404,
        PARTICIPATION_NOT_FOUND: 404,

        ALREADY_EXISTS: 409,
        INVALID_STATE: 409,
        LOBBY_FULL: 409,

        INVALID_DATE: 422
    };

    return {
        status: statuses[code] ?? 500,
        data: {
            success: false,
            code,
            message,
            payload: null
        }
    };
}

const q = request.params ?? {};
const d = request.data ?? {};
const str = v => typeof v === "string" && v.trim().length > 0;
const sql = (s, ...args) => connection.sql(s, ...args);
const one = async (s, ...args) => (await sql(s, ...args))[0] ?? null;
async function actor(id) {
    return one("SELECT id, estado FROM usuarios WHERE id = ?", id);
}
if (!str(q.id) || !str(q.usuarioId)) return fail("MISSING_PARAMS", "Faltan identificadores");
const u = await actor(q.usuarioId);
if (!u) return fail("USER_NOT_FOUND", "Usuario inexistente");
const l = await one(`SELECT l.id, l.organizadorId, l.categoriaId, l.titulo, l.descripcion,
 l.fechaHora, l.zonaId, l.cupoMaximo, l.tipoAcceso, l.visibilidad, l.nivel, l.estado,
 l.canceladoEn, CASE WHEN l.organizadorId = ? THEN l.motivoRechazo END AS motivoRechazo,
 CASE WHEN l.organizadorId = ? THEN NOT (
   EXISTS(SELECT 1 FROM participaciones p WHERE p.lobbyId = l.id) OR
   EXISTS(SELECT 1 FROM mensajes m WHERE m.lobbyId = l.id) OR
   EXISTS(SELECT 1 FROM reportes r WHERE r.lobbyId = l.id)
 ) END AS sinDependencias,
 l.latitud, l.longitud, l.nombreLugar, l.direccion, l.referencia,
 c.nombre AS categoria, u.nombre AS organizador,
 (SELECT COUNT(*) FROM participaciones p WHERE p.lobbyId=l.id AND p.estado='CONFIRMADA') AS participantesConfirmados
 FROM lobbies l JOIN categorias c ON c.id=l.categoriaId JOIN usuarios u ON u.id=l.organizadorId
 WHERE l.id=? AND (l.organizadorId=? OR
 (l.visibilidad='PUBLICO' AND l.estado NOT IN ('PENDIENTE_MODERACION','BLOQUEADO')) OR
 EXISTS(SELECT 1 FROM participaciones p WHERE p.lobbyId=l.id AND p.usuarioId=? AND (
     (l.visibilidad='PRIVADO' AND l.estado NOT IN ('PENDIENTE_MODERACION','BLOQUEADO') AND p.estado IN ('PENDIENTE','CONFIRMADA')) OR
     (l.canceladoEn IS NOT NULL AND p.estado='CONFIRMADA'))))`, q.usuarioId,q.usuarioId,q.id,q.usuarioId,q.usuarioId);
if (!l) return fail("LOBBY_NOT_FOUND", "Lobby no disponible");
return ok("OK", "Lobby encontrado", l);
