// Bundle with _shared/firebase-auth.js before deploying. The generated output is self-contained.
// @include _shared/firebase-auth.js
const auth = await authenticate(request);
if (auth.response) return auth.response;
if (!auth.datos || typeof auth.datos !== "object" || Array.isArray(auth.datos) || !validName(auth.datos.nombre)) {
    return fail(400, "INVALID_DATA", "nombre debe tener entre 2 y 80 caracteres");
}
const sql = (s, ...args) => connection.sql(s, ...args);
const exists = (await sql("SELECT id FROM usuarios WHERE id=?", auth.claims.sub))[0] ?? null;
if (!exists) return fail(404, "USER_NOT_FOUND", "Perfil inexistente");
await sql("UPDATE usuarios SET nombre=? WHERE id=?", auth.datos.nombre.trim(), auth.claims.sub);
const row = (await sql("SELECT id, nombre, email, reputacionKarma, estado, rol FROM usuarios WHERE id=?", auth.claims.sub))[0] ?? null;
return row ? ok(200, "UPDATED", "Perfil actualizado", row) : fail(503, "PROFILE_UNAVAILABLE", "No se pudo leer el perfil");
