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

const auth = await vp2Authenticate(request); if (auth.error) return auth.error; if (!auth.claims.email_verified) return vp2Result(401,"UNAUTHENTICATED","Correo no verificado"); if (typeof auth.datos.nombre !== "string" || auth.datos.nombre.trim().length < 2 || auth.datos.nombre.trim().length > 80) return vp2Result(400,"INVALID_DATA","nombre debe tener entre 2 y 80 caracteres"); const existing = await vp2Current(auth.claims); if (!existing) await connection.sql("INSERT INTO usuarios(id,nombre,email,reputacionKarma,estado,rol) VALUES(?,?,?,0,'ACTIVA','USUARIO') ON CONFLICT(id) DO NOTHING",auth.claims.sub,auth.datos.nombre.trim(),auth.claims.email.trim().toLowerCase()); const row = await vp2Current(auth.claims); return row ? vp2Result(200,"OK","Perfil disponible",row,true) : vp2Result(503,"PROFILE_UNAVAILABLE","Perfil no disponible");
