// Shared source. Run scripts/build-functions.js before pasting a function into SQLite Cloud.
const FIREBASE_PROJECT = "vamospues-7f22f";
const FIREBASE_ISSUER = `https://securetoken.google.com/${FIREBASE_PROJECT}`;
const GOOGLE_KEYS_URL = "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const MAX_BODY = 32 * 1024;
let cachedKeys = null;
let cachedKeysUntil = 0;

function b64url(value) {
    const padded = value.replace(/-/g, "+").replace(/_/g, "/") + "===".slice((value.length + 3) % 4);
    return Uint8Array.from(atob(padded), c => c.charCodeAt(0));
}

function jsonPart(value) {
    try { return JSON.parse(new TextDecoder().decode(b64url(value))); }
    catch (_) { return null; }
}

function fail(status, code, message) {
    return { status, data: { success: false, code, message, payload: null } };
}

function ok(status, code, message, payload) {
    return { status, data: { success: true, code, message, payload } };
}

async function publicKeys() {
    const now = Date.now();
    if (cachedKeys && cachedKeysUntil > now) return cachedKeys;
    let response;
    try { response = await fetch(GOOGLE_KEYS_URL); }
    catch (_) { throw new Error("KEYS_UNAVAILABLE"); }
    if (!response.ok) throw new Error("KEYS_UNAVAILABLE");
    let body;
    try { body = await response.json(); } catch (_) { throw new Error("KEYS_UNAVAILABLE"); }
    const maxAge = Number((response.headers.get("cache-control") || "").match(/max-age=(\d+)/i)?.[1] || 300);
    cachedKeys = body;
    cachedKeysUntil = now + Math.min(Math.max(maxAge, 60), 86400) * 1000;
    return body;
}

async function verifyJwt(token) {
    const pieces = typeof token === "string" ? token.split(".") : [];
    if (pieces.length !== 3) return null;
    const header = jsonPart(pieces[0]);
    const claims = jsonPart(pieces[1]);
    if (!header || !claims || header.alg !== "RS256" || typeof header.kid !== "string") return null;
    if (claims.aud !== FIREBASE_PROJECT || claims.iss !== FIREBASE_ISSUER || typeof claims.sub !== "string" || claims.sub.length > 128) return null;
    const now = Math.floor(Date.now() / 1000);
    if (!Number.isInteger(claims.exp) || claims.exp <= now || !Number.isInteger(claims.iat) || claims.iat > now + 60) return null;
    if (!Number.isInteger(claims.auth_time) || claims.auth_time > now + 60 || claims.auth_time > claims.iat) return null;
    if (claims.email !== undefined && (typeof claims.email !== "string" || claims.email.length > 320)) return null;
    if (claims.email_verified !== true) return null;
    const keys = await publicKeys();
    const jwk = keys[header.kid];
    if (!jwk) return null;
    let key;
    try {
        key = await crypto.subtle.importKey("jwk", jwk, { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["verify"]);
        const valid = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, b64url(pieces[2]), new TextEncoder().encode(`${pieces[0]}.${pieces[1]}`));
        return valid ? claims : null;
    } catch (_) { return null; }
}

async function authenticate(request) {
    if (request?.method && request.method !== "POST") return { response: fail(405, "METHOD_NOT_ALLOWED", "Use POST") };
    const body = request?.data;
    if (!body || typeof body !== "object" || Array.isArray(body) || !Object.prototype.hasOwnProperty.call(body, "datos")) {
        return { response: fail(400, "INVALID_DATA", "datos es obligatorio") };
    }
    let raw;
    try { raw = JSON.stringify(body); } catch (_) { return { response: fail(400, "INVALID_DATA", "JSON inválido") }; }
    if (raw.length > MAX_BODY) return { response: fail(413, "PAYLOAD_TOO_LARGE", "Solicitud demasiado grande") };
    if (!body.firebaseToken || typeof body.firebaseToken !== "string") return { response: fail(401, "UNAUTHENTICATED", "Token requerido") };
    let claims;
    try { claims = await verifyJwt(body.firebaseToken); }
    catch (error) { if (error.message === "KEYS_UNAVAILABLE") return { response: fail(503, "AUTH_INFRASTRUCTURE", "Verificación temporalmente no disponible") }; throw error; }
    if (!claims) return { response: fail(401, "UNAUTHENTICATED", "Token inválido") };
    return { claims, datos: body.datos };
}

function validName(value) { return typeof value === "string" && value.trim().length >= 2 && value.trim().length <= 80; }
function emailOf(claims) { return typeof claims.email === "string" ? claims.email.trim().toLowerCase() : ""; }
