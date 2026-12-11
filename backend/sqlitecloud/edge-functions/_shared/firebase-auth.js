const FIREBASE_PROJECT = "vamospues-7f22f";
const FIREBASE_ISSUER = `https://securetoken.google.com/${FIREBASE_PROJECT}`;
const GOOGLE_KEYS_URL = "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";
const SIGNATURE_ALGORITHM = "RSASSA-PKCS1-v1_5";
const MAX_BODY = 32 * 1024;
let keysCache;
let keysRequest;

function vp2Result(status, code, message, payload = null) {
    return { status, data: { success: status >= 200 && status < 300, code, message, payload } };
}

function vp2Object(value) {
    return value !== null && typeof value === "object" && !Array.isArray(value);
}

function decodeBase64Url(value) {
    if (!/^[A-Za-z0-9_-]+$/.test(value) || value.length % 4 === 1) throw new Error("Invalid base64url");
    const padded = value.replace(/-/g, "+").replace(/_/g, "/") + "=".repeat((4 - value.length % 4) % 4);
    return Uint8Array.from(atob(padded), character => character.charCodeAt(0));
}

async function fetchKeys() {
    const response = await fetch(GOOGLE_KEYS_URL, { redirect: "error" });
    if (!response.ok) throw new Error("Keys unavailable");
    const body = await response.json();
    if (!Array.isArray(body?.keys)) throw new Error("Invalid key set");
    const keys = new Map();
    for (const jwk of body.keys) {
        if (jwk?.kty === "RSA" && typeof jwk.kid === "string" && jwk.kid &&
            typeof jwk.n === "string" && typeof jwk.e === "string" &&
            (!jwk.alg || jwk.alg === "RS256") && (!jwk.use || jwk.use === "sig")) {
            keys.set(jwk.kid, jwk);
        }
    }
    if (keys.size === 0) throw new Error("Empty key set");
    const control = response.headers.get("cache-control") || "";
    const maxAge = Number(control.match(/(?:^|,)\s*max-age=(\d+)/i)?.[1] ?? 0);
    const age = Number(response.headers.get("age") || 0);
    const seconds = /\bno-(?:store|cache)\b/i.test(control)
        ? 0 : Math.min(86400, Math.max(0, maxAge - age));
    keysCache = { keys, expires: Date.now() + seconds * 1000 };
    return keys;
}

async function publicKeys() {
    if (keysCache?.expires > Date.now()) return keysCache.keys;
    keysRequest ??= fetchKeys().finally(() => { keysRequest = undefined; });
    return keysRequest;
}

async function verifyFirebaseToken(token) {
    const parts = token.split(".");
    if (parts.length !== 3) return null;
    let header, claims, signature;
    try {
        const decoder = new TextDecoder("utf-8", { fatal: true });
        header = JSON.parse(decoder.decode(decodeBase64Url(parts[0])));
        claims = JSON.parse(decoder.decode(decodeBase64Url(parts[1])));
        signature = decodeBase64Url(parts[2]);
    } catch (_) {
        return null;
    }
    const now = Math.floor(Date.now() / 1000);
    if (!vp2Object(header) || header.alg !== "RS256" || typeof header.kid !== "string" ||
        !header.kid || header.kid.length > 128 || Object.hasOwn(header, "crit") ||
        Object.hasOwn(header, "b64") || !vp2Object(claims) ||
        claims.aud !== FIREBASE_PROJECT || claims.iss !== FIREBASE_ISSUER ||
        typeof claims.sub !== "string" || !claims.sub.trim() || claims.sub.length > 128 ||
        !Number.isSafeInteger(claims.exp) || claims.exp <= now ||
        !Number.isSafeInteger(claims.iat) || claims.iat <= 0 || claims.iat > now ||
        !Number.isSafeInteger(claims.auth_time) || claims.auth_time <= 0 || claims.auth_time > claims.iat) {
        return null;
    }
    const jwk = (await publicKeys()).get(header.kid);
    if (!jwk || signature.length !== decodeBase64Url(jwk.n).length) return null;
    const key = await crypto.subtle.importKey("jwk", jwk, { name: SIGNATURE_ALGORITHM, hash: "SHA-256" }, false, ["verify"]);
    const signed = new TextEncoder().encode(`${parts[0]}.${parts[1]}`);
    return await crypto.subtle.verify(SIGNATURE_ALGORITHM, key, signature, signed) ? claims : null;
}

async function authenticate(request) {
    if (request?.method !== "POST") {
        return { error: vp2Result(405, "METHOD_NOT_ALLOWED", "Use POST") };
    }
    const body = request.data;
    if (!vp2Object(body) || !Object.hasOwn(body, "datos") || !vp2Object(body.datos)) {
        return { error: vp2Result(400, "INVALID_DATA", "datos debe ser un objeto JSON") };
    }
    let raw;
    try { raw = JSON.stringify(body); }
    catch (_) { return { error: vp2Result(400, "INVALID_DATA", "JSON inválido") }; }
    if (new TextEncoder().encode(raw).length > MAX_BODY) {
        return { error: vp2Result(413, "PAYLOAD_TOO_LARGE", "Solicitud demasiado grande") };
    }
    if (!Object.hasOwn(body, "firebaseToken") || typeof body.firebaseToken !== "string" || !body.firebaseToken) {
        return { error: vp2Result(401, "UNAUTHENTICATED", "Token requerido") };
    }
    let claims;
    try { claims = await verifyFirebaseToken(body.firebaseToken); }
    catch (_) {
        return { error: vp2Result(503, "AUTH_INFRASTRUCTURE", "Verificación temporalmente no disponible") };
    }
    if (!claims) return { error: vp2Result(401, "UNAUTHENTICATED", "Token inválido") };
    const email = typeof claims.email === "string" ? claims.email.trim() : "";
    if (claims.email_verified !== true || !email || email.length > 320) {
        return { error: vp2Result(403, "EMAIL_NOT_VERIFIED", "Se requiere un correo verificado") };
    }
    return { uid: claims.sub, email: email.toLowerCase(), datos: body.datos };
}
