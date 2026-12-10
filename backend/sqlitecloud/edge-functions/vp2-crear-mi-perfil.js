// Bundle with _shared/firebase-auth.js before deploying. The generated output is self-contained.
// @include _shared/firebase-auth.js
const auth = await authenticate(request);
if (auth.response) return auth.response;
if (!auth.datos || typeof auth.datos !== "object" || Array.isArray(auth.datos) || !validName(auth.datos.nombre)) {
    return fail(400, "INVALID_DATA", "nombre debe tener entre 2 y 80 caracteres");
}
const email = emailOf(auth.claims);
if (!email) return fail(400, "INVALID_DATA", "El token no contiene correo verificado");
const sql = (s, ...args) => connection.sql(s, ...args);
await sql("INSERT INTO usuarios(id,nombre,email,reputacionKarma,estado,rol) VALUES(?,?,?,0,'ACTIVA','USUARIO') ON CONFLICT(id) DO NOTHING", auth.claims.sub, auth.datos.nombre.trim(), email);
const row = (await sql("SELECT id, nombre, email, reputacionKarma, estado, rol FROM usuarios WHERE id=?", auth.claims.sub))[0] ?? null;
if (!row) return fail(503, "PROFILE_UNAVAILABLE", "No se pudo crear el perfil");
return ok(200, "OK", "Perfil disponible", row);
