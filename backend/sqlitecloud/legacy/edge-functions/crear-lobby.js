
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
if (!str(d.organizadorId)) return fail("MISSING_PARAMS", "Falta organizadorId");
const error=validarLobby(d); if(error) return error;
return tx(async()=>{
 const u=await actor(d.organizadorId);
 if(!u) return fail("USER_NOT_FOUND", "Organizador inexistente");
 if(u.estado!=="ACTIVA") return fail("USER_INACTIVE", "Cuenta inactiva");
 if(!await one("SELECT id FROM categorias WHERE id=?",d.categoriaId)) return fail("CATEGORY_NOT_FOUND", "Categoria inexistente");
 const rows=await sql(`INSERT INTO lobbies(id,organizadorId,categoriaId,titulo,descripcion,fechaHora,zonaId,cupoMaximo,tipoAcceso,visibilidad,codigoInvitacion,nivel,estado,latitud,longitud,nombreLugar,direccion,referencia)
 VALUES(lower(hex(randomblob(16))),?,?,?,?,?,?,?,?,?,CASE WHEN ?='PRIVADO' THEN 'VP-'||upper(hex(randomblob(8))) ELSE '' END,?,'PENDIENTE_MODERACION',?,?,?,?,?)
 RETURNING id,titulo,tipoAcceso,visibilidad,nivel,estado`,d.organizadorId,d.categoriaId,d.titulo.trim(),d.descripcion.trim(),d.fechaHora,d.zonaId,d.cupoMaximo,d.tipoAcceso,d.visibilidad,d.visibilidad,d.nivel,d.latitud,d.longitud,d.nombreLugar.trim(),d.direccion??"",d.referencia??"");
 return ok("CREATED", "Lobby creado", rows[0]);
});
