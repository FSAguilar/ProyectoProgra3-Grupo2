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
if(!str(q.lobbyId)||!str(q.usuarioId)) return fail("MISSING_PARAMS", "Faltan identificadores");
return tx(async()=>{
 const l=await one("SELECT id,estado,cupoMaximo FROM lobbies WHERE id=?",q.lobbyId);
 if(!l) return fail("LOBBY_NOT_FOUND", "Lobby inexistente");
 if(!["PENDIENTE_MODERACION","ACTIVO","LLENO"].includes(l.estado)) return fail("INVALID_STATE", "No se puede cancelar en este estado");
 const p=await one("SELECT estado FROM participaciones WHERE lobbyId=? AND usuarioId=?",q.lobbyId,q.usuarioId);
 if(!p) return fail("PARTICIPATION_NOT_FOUND", "Participacion inexistente");
 if(!["PENDIENTE","CONFIRMADA"].includes(p.estado)) return fail("INVALID_STATE", "Participacion no activa");
 const rows=await sql("UPDATE participaciones SET estado='CANCELADA' WHERE lobbyId=? AND usuarioId=? RETURNING *",q.lobbyId,q.usuarioId);
 if(rows.length!==1) throw new Error("Cancelacion inconsistente");
 if(p.estado==="CONFIRMADA"&&l.estado==="LLENO") {
   const n=(await one("SELECT COUNT(*) AS n FROM participaciones WHERE lobbyId=? AND estado='CONFIRMADA'",q.lobbyId)).n;
   if(n<l.cupoMaximo) await sql("UPDATE lobbies SET estado='ACTIVO' WHERE id=?",q.lobbyId);
 }
 return ok("UPDATED", "Participacion cancelada",rows[0]);
});