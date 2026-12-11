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
        HAS_DEPENDENCIES: 409,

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
// Usar solo después de superar la prueba de transacciones.
async function tx(work) {
    await sql("BEGIN IMMEDIATE");
    try {
        const response = await work();
        await sql(response.data.success ? "COMMIT" : "ROLLBACK");
        return response;
    } catch (e) {
        try { await sql("ROLLBACK"); } catch (_) {}
        throw new Error("Error interno de persistencia");
    }
}
if(!str(q.id)||!str(q.usuarioId)) return fail("MISSING_PARAMS", "Faltan identificadores");
return tx(async()=>{
 const l=await one("SELECT id,organizadorId,estado FROM lobbies WHERE id=?",q.id);
 if(!l) return fail("LOBBY_NOT_FOUND", "Lobby inexistente");
 if(l.organizadorId!==q.usuarioId) return fail("FORBIDDEN", "Solo el organizador puede eliminar en esta demo");
 if(!["PENDIENTE_MODERACION","ACTIVO","LLENO"].includes(l.estado)) return fail("INVALID_STATE", "Estado no eliminable en esta demo");
 if(await one("SELECT 1 FROM participaciones WHERE lobbyId=? LIMIT 1",q.id)) return fail("HAS_DEPENDENCIES", "El lobby tiene participaciones");
 const rows=await sql("DELETE FROM lobbies WHERE id=? RETURNING id,titulo",q.id);
 return ok("DELETED", "Lobby eliminado",rows[0]);
});
