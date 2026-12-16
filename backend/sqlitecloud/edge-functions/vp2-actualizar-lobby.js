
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
if(!str(q.id)||!str(q.usuarioId)) return fail("MISSING_PARAMS", "Faltan identificadores");
const error=validarLobby(d); if(error) return error;
return tx(async()=>{
 const u=await actor(q.usuarioId);
 if(!u) return fail("USER_NOT_FOUND", "Usuario inexistente");
 if(u.estado!=="ACTIVA") return fail("USER_INACTIVE", "Cuenta inactiva");
 const l=await one("SELECT * FROM lobbies WHERE id=?",q.id);
 if(!l) return fail("LOBBY_NOT_FOUND", "Lobby inexistente");
 if(l.organizadorId!==q.usuarioId) return fail("FORBIDDEN", "Solo el organizador puede editar");
 const rechazado = l.estado === "BLOQUEADO" && l.motivoRechazo;
 if (l.canceladoEn || !(["PENDIENTE_MODERACION", "ACTIVO", "LLENO"].includes(l.estado) || rechazado)) {
     return fail("INVALID_STATE", "Estado no editable");
 }
 if(!await one("SELECT id FROM categorias WHERE id=?",d.categoriaId)) return fail("CATEGORY_NOT_FOUND", "Categoria inexistente");
 const n=(await one("SELECT COUNT(*) AS n FROM participaciones WHERE lobbyId=? AND estado='CONFIRMADA'",q.id)).n;
 if(d.cupoMaximo<n) return fail("INVALID_DATA", "Cupo inferior a confirmados");
 const contenido = {
     categoriaId: d.categoriaId,
     titulo: d.titulo.trim(),
     descripcion: d.descripcion.trim(),
     fechaHora: d.fechaHora,
     zonaId: d.zonaId,
     cupoMaximo: d.cupoMaximo,
     tipoAcceso: d.tipoAcceso,
     visibilidad: d.visibilidad,
     nivel: d.nivel,
     latitud: d.latitud,
     longitud: d.longitud,
     nombreLugar: d.nombreLugar.trim(),
     direccion: d.direccion ?? "",
     referencia: d.referencia ?? "",
 };
 const camposRespuesta = "id,titulo,descripcion,cupoMaximo,tipoAcceso,visibilidad,nivel,estado";
 const modificado = Object.entries(contenido).some(([campo, valor]) => l[campo] !== valor);
 if (!modificado) {
     const actual = Object.fromEntries(camposRespuesta.split(",").map(campo => [campo, l[campo]]));
     return ok("UPDATED", "El lobby ya tiene esos datos", actual);
 }
 const [actualizado] = await sql(`
     UPDATE lobbies
     SET categoriaId=?, titulo=?, descripcion=?, fechaHora=?, zonaId=?, cupoMaximo=?,
         tipoAcceso=?, visibilidad=?, nivel=?, latitud=?, longitud=?, nombreLugar=?,
         direccion=?, referencia=?, estado='PENDIENTE_MODERACION', motivoRechazo=NULL,
         codigoInvitacion=CASE WHEN ?='PUBLICO' THEN ''
             WHEN codigoInvitacion='' THEN 'VP-'||upper(hex(randomblob(8)))
             ELSE codigoInvitacion END
     WHERE id=?
     RETURNING ${camposRespuesta}
 `, contenido.categoriaId, contenido.titulo, contenido.descripcion, contenido.fechaHora,
     contenido.zonaId, contenido.cupoMaximo, contenido.tipoAcceso, contenido.visibilidad,
     contenido.nivel, contenido.latitud, contenido.longitud, contenido.nombreLugar,
     contenido.direccion, contenido.referencia, contenido.visibilidad, q.id);
 return ok("UPDATED", "Lobby actualizado y enviado a revisión", actualizado);
});
