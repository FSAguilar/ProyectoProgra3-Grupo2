const VP2_PROJECT = "vamospues-7f22f";
const VP2_ISSUER = `https://securetoken.google.com/${VP2_PROJECT}`;
const VP2_KEYS_URL = "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
let vp2KeyCache = null;
let vp2KeyExpiry = 0;

function vp2Result(status, code, message, payload = null, success = false) {
    return { status, data: { success, code, message, payload } };
}
function vp2Decode(part) {
    try {
        const value = part.replace(/-/g, "+").replace(/_/g, "/");
        return JSON.parse(new TextDecoder().decode(Uint8Array.from(atob(value + "===".slice((value.length + 3) % 4)), c => c.charCodeAt(0))));
    } catch (_) { return null; }
}
async function vp2Keys() {
    if (vp2KeyCache && vp2KeyExpiry > Date.now()) return vp2KeyCache;
    let response;
    try { response = await fetch(VP2_KEYS_URL); } catch (_) { throw new Error("VP2_KEYS_UNAVAILABLE"); }
    if (!response.ok) throw new Error("VP2_KEYS_UNAVAILABLE");
    const body = await response.json();
    const keys = Array.isArray(body.keys)
        ? Object.fromEntries(body.keys.filter(key => typeof key.kid === "string").map(key => [key.kid, key]))
        : body;
    const seconds = Number(response.headers.get("cache-control")?.match(/max-age=(\d+)/i)?.[1] || 300);
    vp2KeyCache = keys;
    vp2KeyExpiry = Date.now() + Math.min(Math.max(seconds, 60), 86400) * 1000;
    return keys;
}
async function vp2Verify(token) {
    const parts = typeof token === "string" ? token.split(".") : [];
    if (parts.length !== 3) return null;
    const header = vp2Decode(parts[0]), claims = vp2Decode(parts[1]);
    if (!header || !claims || header.alg !== "RS256" || typeof header.kid !== "string") return null;
    const now = Math.floor(Date.now() / 1000);
    if (claims.aud !== VP2_PROJECT || claims.iss !== VP2_ISSUER || typeof claims.sub !== "string" || !claims.sub || claims.sub.length > 128 ||
        !Number.isInteger(claims.exp) || claims.exp <= now || !Number.isInteger(claims.iat) || claims.iat > now + 60 ||
        !Number.isInteger(claims.auth_time) || claims.auth_time > now + 60 || claims.auth_time > claims.iat || claims.email_verified !== true ||
        typeof claims.email !== "string" || claims.email.length > 320) return null;
    const jwk = (await vp2Keys())[header.kid];
    if (!jwk) return null;
    try {
        const key = await crypto.subtle.importKey("jwk", jwk, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]);
        return await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, Uint8Array.from(atob(parts[2].replace(/-/g, "+").replace(/_/g, "/") + "===".slice((parts[2].length + 3) % 4)), c => c.charCodeAt(0)), new TextEncoder().encode(`${parts[0]}.${parts[1]}`)) ? claims : null;
    } catch (_) { return null; }
}
async function vp2Authenticate(request) {
    if (request?.method && request.method !== "POST") return { error: vp2Result(405, "METHOD_NOT_ALLOWED", "Use POST") };
    const body = request?.data;
    if (!body || typeof body !== "object" || Array.isArray(body) || !Object.hasOwn(body, "firebaseToken") || !Object.hasOwn(body, "datos") || !body.datos || typeof body.datos !== "object" || Array.isArray(body.datos))
        return { error: vp2Result(400, "INVALID_DATA", "Se requieren firebaseToken y datos") };
    if (JSON.stringify(body).length > 32768) return { error: vp2Result(413, "PAYLOAD_TOO_LARGE", "Solicitud demasiado grande") };
    if (typeof body.firebaseToken !== "string") return { error: vp2Result(401, "UNAUTHENTICATED", "Token requerido") };
    try {
        const claims = await vp2Verify(body.firebaseToken);
        return claims ? { claims, datos: body.datos } : { error: vp2Result(401, "UNAUTHENTICATED", "Token inválido") };
    } catch (error) {
        if (error.message === "VP2_KEYS_UNAVAILABLE") return { error: vp2Result(503, "AUTH_INFRASTRUCTURE", "Verificación temporalmente no disponible") };
        throw error;
    }
}
async function vp2Current(claims) {
    const row = (await connection.sql("SELECT id,nombre,email,reputacionKarma,estado,rol FROM usuarios WHERE id=?", claims.sub))[0] ?? null;
    return row;
}
async function vp2RequireActive(claims, roles = ["USUARIO", "REVISOR", "ADMINISTRADOR"]) {
    const user = await vp2Current(claims);
    if (!user) return { error: vp2Result(404, "USER_NOT_FOUND", "Perfil inexistente") };
    if (user.estado !== "ACTIVA") return { error: vp2Result(403, "USER_INACTIVE", "Cuenta inactiva") };
    if (!roles.includes(user.rol)) return { error: vp2Result(403, "FORBIDDEN", "Permiso insuficiente") };
    return { user };
}

const VP2_DEFINITIONS = {
    "vp2-me": { profile: "me" },
    "vp2-crear-mi-perfil": { profile: "create" },
    "vp2-actualizar-mi-perfil": { profile: "update" },
    "vp2-get-categorias": { legacy: "get-categorias", public: true },
    "vp2-get-categoria": { legacy: "get-categoria", public: true },
    "vp2-get-lobbies-publicos-activos": { legacy: "get-lobbies-publicos-activos", public: true },
    "vp2-get-lobbies-categoria": { legacy: "get-lobbies-categoria", public: true },
    "vp2-get-lobby": { legacy: "get-lobby", actor: "usuarioId", public: true },
    "vp2-get-mis-lobbies": { legacy: "get-mis-lobbies", actor: "usuarioId" },
    "vp2-get-lobbies-detalle": { legacy: "get-lobbies-detalle", roles: ["ADMINISTRADOR"] },
    "vp2-get-lobbies-pendientes": { legacy: "get-lobbies-pendientes", roles: ["REVISOR", "ADMINISTRADOR"] },
    "vp2-get-participaciones": { legacy: "get-participaciones", actor: "usuarioId" },
    "vp2-crear-lobby": { legacy: "crear-lobby", dataActor: "organizadorId" },
    "vp2-actualizar-lobby": { legacy: "actualizar-lobby", actor: "usuarioId" },
    "vp2-eliminar-lobby": { legacy: "eliminar-lobby", actor: "usuarioId" },
    "vp2-crear-participacion": { legacy: "crear-participacion", dataActor: "usuarioId" },
    "vp2-actualizar-participacion": { legacy: "actualizar-participacion", dataActor: "usuarioId" },
    "vp2-eliminar-participacion": { legacy: "eliminar-participacion", actor: "usuarioId" },
    "vp2-resolver-solicitud": { legacy: "resolver-solicitud", actor: "usuarioId" },
    "vp2-revisar-lobby": { legacy: "revisar-lobby", roles: ["REVISOR", "ADMINISTRADOR"], actor: "usuarioId" },
    "vp2-crear-categoria": { legacy: "crear-categoria", roles: ["ADMINISTRADOR"] },
    "vp2-actualizar-categoria": { legacy: "actualizar-categoria", roles: ["ADMINISTRADOR"], actor: "usuarioId" },
    "vp2-eliminar-categoria": { legacy: "eliminar-categoria", roles: ["ADMINISTRADOR"], actor: "usuarioId" }
};

const auth = await vp2Authenticate(request);
if (auth.error) return auth.error;
const permission = await vp2RequireActive(auth.claims, ["USUARIO","REVISOR","ADMINISTRADOR"]); if (permission.error) return permission.error;
const params = { ...(request.params || {}), ...(auth.datos || {}) };
const datos = { ...auth.datos };

datos.usuarioId = auth.claims.sub;
const vp2Request = { params, data: datos };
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
const q = vp2Request.params ?? {};
const d = vp2Request.data ?? {};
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
