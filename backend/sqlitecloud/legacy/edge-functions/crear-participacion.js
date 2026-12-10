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
function fechaValida(s) {
    if (typeof s !== "string" || !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}$/.test(s)) return false;
    const ms = Date.parse(s + "-04:00");
    return Number.isFinite(ms) &&
        new Date(ms - 4 * 3600000).toISOString().slice(0, 19) === s && ms > Date.now();
}
function validarLobby(d) {
    if (![d.categoriaId, d.titulo, d.descripcion, d.nombreLugar].every(str) ||
        !Number.isInteger(d.cupoMaximo) || d.cupoMaximo < 1 ||
        !Number.isFinite(d.latitud) || Math.abs(d.latitud) > 90 ||
        !Number.isFinite(d.longitud) || Math.abs(d.longitud) > 180 ||
        !["AUTOMATICO", "CON_APROBACION"].includes(d.tipoAcceso) ||
        !["PUBLICO", "PRIVADO"].includes(d.visibilidad) ||
        !["PRINCIPIANTE", "AVANZADO"].includes(d.nivel) ||
        d.zonaId !== "America/La_Paz" ||
        (d.direccion != null && typeof d.direccion !== "string") ||
        (d.referencia != null && typeof d.referencia !== "string"))
        return fail("INVALID_DATA", "Datos del lobby invalidos");
    if (!fechaValida(d.fechaHora)) return fail("INVALID_DATE", "La fecha debe ser futura y valida");
    return null;
}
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
if(!str(d.lobbyId)||!str(d.usuarioId)) return fail("MISSING_PARAMS", "Faltan identificadores");
return tx(async()=>{
 const u=await actor(d.usuarioId);
 if(!u) return fail("USER_NOT_FOUND", "Usuario inexistente");
 if(u.estado!=="ACTIVA") return fail("USER_INACTIVE", "Cuenta inactiva");
 const l=await one("SELECT * FROM lobbies WHERE id=?",d.lobbyId);
 if(!l) return fail("LOBBY_NOT_FOUND", "Lobby inexistente");
 if(l.organizadorId===d.usuarioId) return fail("FORBIDDEN", "El organizador ya forma parte del lobby");
 if(l.visibilidad==="PRIVADO" && (!str(d.codigoInvitacion)||!l.codigoInvitacion||d.codigoInvitacion.trim()!==l.codigoInvitacion)) return fail("INVALID_INVITATION", "Invitacion invalida");
 if(l.estado==="LLENO") return fail("LOBBY_FULL", "No quedan cupos");
 if(l.estado!=="ACTIVO") return fail("INVALID_STATE", "Lobby no admite inscripciones");
 if(l.zonaId!=="America/La_Paz"||!fechaValida(l.fechaHora)) return fail("INVALID_DATE", "Evento vencido o fecha no admitida");
 const c=await one("SELECT requiereVerificacionEdad FROM categorias WHERE id=?",l.categoriaId);
 if(!c) return fail("CATEGORY_NOT_FOUND", "Categoria inexistente");
 if(c.requiereVerificacionEdad!==0) return fail("AGE_VERIFICATION_REQUIRED", "Categoria requiere verificacion de edad");
 const p=await one("SELECT estado FROM participaciones WHERE lobbyId=? AND usuarioId=?",d.lobbyId,d.usuarioId);
 if(p&&p.estado!=="CANCELADA") return fail(p.estado==="RECHAZADA"?"FORBIDDEN":"ALREADY_EXISTS", "Participacion ya registrada");
 const n=(await one("SELECT COUNT(*) AS n FROM participaciones WHERE lobbyId=? AND estado='CONFIRMADA'",d.lobbyId)).n;
 if(n>=l.cupoMaximo) return fail("LOBBY_FULL", "No quedan cupos");
 if(!["AUTOMATICO","CON_APROBACION"].includes(l.tipoAcceso)) throw new Error("Tipo de acceso inconsistente");
 const estado=l.tipoAcceso==="AUTOMATICO"?"CONFIRMADA":"PENDIENTE";
 const rows=await sql(`INSERT INTO participaciones(lobbyId,usuarioId,fechaUnion,estado,checkInRealizado) VALUES(?,?,?,?,0)
 ON CONFLICT(lobbyId,usuarioId) DO UPDATE SET fechaUnion=excluded.fechaUnion,estado=excluded.estado,checkInRealizado=0
 WHERE participaciones.estado='CANCELADA' RETURNING *`,d.lobbyId,d.usuarioId,new Date().toISOString(),estado);
 if(rows.length!==1) throw new Error("Inscripcion inconsistente");
 if(estado==="CONFIRMADA"&&n+1>=l.cupoMaximo) await sql("UPDATE lobbies SET estado='LLENO' WHERE id=?",d.lobbyId);
 return ok(p?"UPDATED":"CREATED", "Participacion registrada",rows[0]);
});