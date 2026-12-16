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
if(!str(q.lobbyId)||!str(q.usuarioId)) return fail("MISSING_PARAMS", "Faltan identificadores");
const l=await one("SELECT id,organizadorId FROM lobbies WHERE id=?",q.lobbyId);
if(!l) return fail("LOBBY_NOT_FOUND", "Lobby inexistente");
if(!await actor(q.usuarioId)) return fail("USER_NOT_FOUND", "Usuario inexistente");
const rows=await sql(`SELECT p.lobbyId,p.usuarioId,u.nombre,u.reputacionKarma,p.fechaUnion,p.estado,p.checkInRealizado FROM participaciones p JOIN usuarios u ON u.id=p.usuarioId WHERE p.lobbyId=? AND (?=? OR p.usuarioId=?) ORDER BY p.fechaUnion`,q.lobbyId,q.usuarioId,l.organizadorId,q.usuarioId);
return ok("OK", "Participaciones consultadas",rows);