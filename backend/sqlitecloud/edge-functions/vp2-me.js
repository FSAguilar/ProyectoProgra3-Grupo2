// Bundle with _shared/firebase-auth.js before deploying. The generated output is self-contained.
// @include _shared/firebase-auth.js
const auth = await authenticate(request);
if (auth.response) return auth.response;
const sql = (s, ...args) => connection.sql(s, ...args);
const row = (await sql("SELECT id, nombre, email, reputacionKarma, estado, rol FROM usuarios WHERE id=?", auth.claims.sub))[0] ?? null;
if (!row) return fail(404, "USER_NOT_FOUND", "Perfil inexistente");
return ok(200, "OK", "Perfil encontrado", row);
