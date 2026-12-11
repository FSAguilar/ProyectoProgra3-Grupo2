const assert = require("node:assert/strict");
const crypto = require("node:crypto");
const fs = require("node:fs");
const path = require("node:path");
const { DatabaseSync } = require("node:sqlite");
const test = require("node:test");

const root = path.join(__dirname, "..");
const read = (file) => fs.readFileSync(path.join(root, file), "utf8");
const { publicKey, privateKey } = crypto.generateKeyPairSync("rsa", { modulusLength: 2048 });
const jwk = { ...publicKey.export({ format: "jwk" }), kid: "local-test-key", alg: "RS256", use: "sig" };
const base64 = (value) => Buffer.from(JSON.stringify(value)).toString("base64url");
const AsyncFunction = Object.getPrototypeOf(async function () {}).constructor;

function token(uid, extra = {}) {
    const now = Math.floor(Date.now() / 1000);
    const header = base64({ alg: "RS256", kid: jwk.kid });
    const claims = base64({
        aud: "vamospues-7f22f", iss: "https://securetoken.google.com/vamospues-7f22f",
        sub: uid, iat: now - 10, auth_time: now - 20, exp: now + 3600,
        email_verified: true, email: `${uid}@example.test`, ...extra,
    });
    const signed = `${header}.${claims}`;
    return `${signed}.${crypto.sign("sha256", Buffer.from(signed), privateKey).toString("base64url")}`;
}

function setup(context) {
    const db = new DatabaseSync(":memory:", { enableForeignKeyConstraints: true });
    context.after(() => db.close());
    for (const entry of JSON.parse(read("legacy/schema.json"))) {
        if (entry.type === "table") db.exec(entry.sql);
    }
    for (const entry of JSON.parse(read("legacy/schema.json"))) {
        if (entry.type === "index") db.exec(entry.sql);
    }
    db.exec(read("sql/001_roles.sql"));

    function user(id, rol = "USUARIO", estado = "ACTIVA") {
        db.prepare("INSERT INTO usuarios VALUES (?, ?, ?, 0, ?, ?)").run(id, id, `${id}@example.test`, estado, rol);
    }

    function lobby(id, { owner = "organizador", status = "ACTIVO", capacity = 1,
        access = "AUTOMATICO", visibility = "PUBLICO" } = {}) {
        db.prepare(`INSERT INTO lobbies VALUES (?, ?, 'cat', 'Título', 'Descripción',
            '2099-12-01T10:00:00', 'America/La_Paz', ?, ?, ?, 'INV', 'PRINCIPIANTE',
            ?, -16, -68, 'Lugar', 'Dirección', 'Referencia')`)
            .run(id, owner, capacity, access, visibility, status);
    }

    let statements = 0;
    async function invoke(name, uid, datos = {}, options = {}) {
        const handler = new AsyncFunction("request", "connection", "fetch", "crypto", read(`dist/vp2-${name}.js`));
        return handler({
            method: options.method || "POST",
            params: options.params,
            data: { firebaseToken: Object.hasOwn(options, "token") ? options.token : token(uid), datos },
        }, {
            async sql(statement, ...bindings) {
                statements++;
                if (/^(BEGIN|COMMIT|ROLLBACK)\b/.test(statement)) {
                    db.exec(statement);
                    return [];
                }
                return db.prepare(statement).all(...bindings);
            },
        }, async (url, init) => {
            assert.equal(url, "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com");
            assert.equal(init.redirect, "error");
            if (options.keysUnavailable) throw new Error("simulated key service outage");
            return new Response(JSON.stringify({ keys: [jwk] }), { headers: { "cache-control": "max-age=300" } });
        }, crypto.webcrypto);
    }

    db.exec("INSERT INTO categorias VALUES ('cat', 'Categoría', 0)");
    return { db, user, lobby, invoke, statements: () => statements };
}

test("authentication rejects invalid input before SQLite access", async (t) => {
    const { invoke, statements } = setup(t);
    const scenarios = [
        [{ token: null }, 401, "UNAUTHENTICATED"],
        [{ token: "invalid" }, 401, "UNAUTHENTICATED"],
        [{ token: token("u", { aud: "other-project" }) }, 401, "UNAUTHENTICATED"],
        [{ token: token("u", { exp: 1 }) }, 401, "UNAUTHENTICATED"],
        [{ token: token("u", { email_verified: false }) }, 403, "EMAIL_NOT_VERIFIED"],
        [{ token: token("u", { email: "" }) }, 403, "EMAIL_NOT_VERIFIED"],
        [{ method: "GET" }, 405, "METHOD_NOT_ALLOWED"],
        [{ keysUnavailable: true }, 503, "AUTH_INFRASTRUCTURE"],
    ];
    for (const [options, status, code] of scenarios) {
        const result = await invoke("me", "u", {}, options);
        assert.equal(result.status, status);
        assert.equal(result.data.code, code);
    }
    const signed = token("u").split(".");
    const signature = Buffer.from(signed[2], "base64url");
    signature[0] ^= 1;
    signed[2] = signature.toString("base64url");
    assert.equal((await invoke("me", "u", {}, { token: signed.join(".") })).status, 401);
    assert.equal((await invoke("me", "u", [])).status, 400);
    assert.equal((await invoke("me", "u", { nombre: "ñ".repeat(17000) })).status, 413);
    assert.equal(statements(), 0);
});

test("provisioning is idempotent and does not grant supplied permissions", async (t) => {
    const { db, invoke } = setup(t);
    assert.equal((await invoke("me", "persona")).data.code, "USER_NOT_FOUND");
    const created = await invoke("crear-mi-perfil", "persona", {
        nombre: "  Persona  ", rol: "ADMINISTRADOR", id: "otra", estado: "BANEADA",
    });
    assert.equal(created.status, 201);
    assert.deepEqual({ ...created.data.payload }, {
        id: "persona", nombre: "Persona", email: "persona@example.test", reputacionKarma: 0,
        estado: "ACTIVA", rol: "USUARIO",
    });
    const repeated = await invoke("crear-mi-perfil", "persona", { nombre: "Otro nombre" });
    assert.equal(repeated.status, 200);
    assert.equal(repeated.data.payload.nombre, "Persona");
    db.exec("UPDATE usuarios SET estado = 'SUSPENDIDA' WHERE id = 'persona'");
    assert.equal((await invoke("me", "persona")).data.payload.estado, "SUSPENDIDA");
    assert.equal((await invoke("actualizar-mi-perfil", "persona", { nombre: "Otro" })).status, 403);
    assert.equal((await invoke("get-categorias", "persona")).status, 403);
});

test("moderation uses the current database role and preserves pending transitions", async (t) => {
    const { user, lobby, invoke } = setup(t);
    user("organizador");
    user("revisor-cualquiera", "REVISOR");
    user("administrador", "ADMINISTRADOR");
    user("suspendido", "REVISOR", "SUSPENDIDA");
    lobby("pendiente", { status: "PENDIENTE_MODERACION" });
    lobby("rechazable", { status: "PENDIENTE_MODERACION" });
    assert.equal((await invoke("get-lobbies-pendientes", "organizador", { usuarioId: "revisor-cualquiera" })).status, 403);
    assert.equal((await invoke("get-lobbies-pendientes", "suspendido")).status, 403);
    assert.equal((await invoke("get-lobbies-pendientes", "revisor-cualquiera")).data.payload.length, 2);
    assert.equal((await invoke("revisar-lobby", "organizador", { id: "pendiente", aprobar: true })).status, 403);
    assert.equal((await invoke("revisar-lobby", "revisor-cualquiera", { id: "pendiente", aprobar: true })).data.payload.estado, "ACTIVO");
    assert.equal((await invoke("revisar-lobby", "administrador", { id: "pendiente", aprobar: false })).data.code, "INVALID_STATE");
    assert.equal((await invoke("revisar-lobby", "administrador", { id: "rechazable", aprobar: false })).data.payload.estado, "BLOQUEADO");
    assert.equal((await invoke("crear-categoria", "revisor-cualquiera", { id: "otra", nombre: "Otra", requiereVerificacionEdad: 0 })).status, 403);
    assert.equal((await invoke("crear-categoria", "administrador", { id: "otra", nombre: "Otra", requiereVerificacionEdad: 0 })).status, 201);
});

test("query and body cannot change ownership; partial editing preserves location", async (t) => {
    const { db, user, lobby, invoke } = setup(t);
    user("organizador");
    user("tercero");
    lobby("privado", { visibility: "PRIVADO" });
    assert.equal((await invoke("get-lobby", "tercero", { id: "privado", usuarioId: "organizador" },
        { params: { usuarioId: "organizador" } })).status, 404);
    assert.equal((await invoke("get-lobby", "organizador", {}, { params: { id: "privado" } })).status, 400);
    const fields = { id: "privado", titulo: "Nuevo", descripcion: "Detalle", categoriaId: "cat", cupoMaximo: 2,
        tipoAcceso: "AUTOMATICO", visibilidad: "PRIVADO", nivel: "PRINCIPIANTE", usuarioId: "organizador" };
    assert.equal((await invoke("actualizar-lobby", "tercero", fields)).status, 403);
    assert.equal((await invoke("actualizar-lobby", "organizador", fields)).status, 200);
    const saved = db.prepare("SELECT titulo, latitud, fechaHora, direccion FROM lobbies WHERE id='privado'").get();
    assert.deepEqual({ ...saved }, { titulo: "Nuevo", latitud: -16, fechaHora: "2099-12-01T10:00:00", direccion: "Dirección" });
});

test("participation keeps invitation, organizer, capacity, cancel and purge rules", async (t) => {
    const { db, user, lobby, invoke } = setup(t);
    for (const id of ["organizador", "primera", "segunda", "tercera"]) user(id);
    lobby("evento", { access: "CON_APROBACION", visibility: "PRIVADO" });
    assert.equal((await invoke("crear-participacion", "primera", { lobbyId: "evento" })).data.code, "INVALID_INVITATION");
    for (const id of ["primera", "segunda"]) {
        const result = await invoke("crear-participacion", id, {
            lobbyId: "evento", codigoInvitacion: "INV", usuarioId: "organizador",
        });
        assert.equal(result.data.payload.usuarioId, id);
        assert.equal(result.data.payload.estado, "PENDIENTE");
    }
    const decision = { lobbyId: "evento", participanteId: "primera", aprobar: true };
    assert.equal((await invoke("resolver-solicitud", "tercera", { ...decision, usuarioId: "organizador" })).status, 403);
    assert.equal((await invoke("resolver-solicitud", "organizador", decision)).data.payload.estado, "CONFIRMADA");
    assert.equal((await invoke("resolver-solicitud", "organizador", { ...decision, participanteId: "segunda" })).data.code, "LOBBY_FULL");
    assert.equal((await invoke("eliminar-participacion", "primera", { lobbyId: "evento" })).data.code, "INVALID_STATE");
    const cancel = await invoke("actualizar-participacion", "primera", { lobbyId: "evento" });
    assert.equal(cancel.data.payload.estado, "CANCELADA");
    assert.equal(db.prepare("SELECT estado FROM lobbies WHERE id='evento'").get().estado, "ACTIVO");
    assert.equal((await invoke("eliminar-participacion", "primera", { lobbyId: "evento" })).data.code, "DELETED");
    assert.equal((await invoke("get-participaciones", "organizador", { lobbyId: "evento" })).data.payload.length, 1);
});

test("remaining inventory handles category and lobby reads and writes", async (t) => {
    const { user, invoke } = setup(t);
    user("administrador", "ADMINISTRADOR");
    user("organizador");
    assert.equal((await invoke("get-categorias", "organizador")).data.payload.length, 1);
    assert.equal((await invoke("get-categoria", "organizador", { id: "cat" })).data.payload.id, "cat");
    assert.equal((await invoke("actualizar-categoria", "administrador", {
        id: "cat", nombre: "Actualizada", requiereVerificacionEdad: 0,
    })).data.code, "UPDATED");
    const created = await invoke("crear-lobby", "organizador", {
        organizadorId: "administrador", categoriaId: "cat", titulo: "Nuevo", descripcion: "Detalle",
        fechaHora: "2099-12-01T10:00:00", zonaId: "America/La_Paz", cupoMaximo: 2,
        tipoAcceso: "AUTOMATICO", visibilidad: "PUBLICO", nivel: "PRINCIPIANTE",
        latitud: -16, longitud: -68, nombreLugar: "Lugar",
    });
    assert.equal(created.status, 201);
    const id = created.data.payload.id;
    assert.equal((await invoke("get-mis-lobbies", "organizador")).data.payload[0].organizadorId, "organizador");
    assert.equal((await invoke("get-lobbies-detalle", "organizador")).status, 403);
    assert.equal((await invoke("get-lobbies-detalle", "administrador")).data.payload.length, 1);
    assert.equal((await invoke("eliminar-categoria", "administrador", { id: "cat" })).data.code, "HAS_DEPENDENCIES");
    assert.equal((await invoke("revisar-lobby", "administrador", { id, aprobar: true })).data.code, "UPDATED");
    assert.equal((await invoke("get-lobbies-publicos-activos", "organizador")).data.payload[0].id, id);
    assert.equal((await invoke("get-lobbies-categoria", "organizador", { categoriaId: "cat" })).data.payload[0].id, id);
    assert.equal((await invoke("eliminar-lobby", "organizador", { id })).data.code, "DELETED");
    assert.equal((await invoke("eliminar-categoria", "administrador", { id: "cat" })).data.code, "DELETED");
});

test("SQL scripts match the archived schema and foreign keys in memory", (t) => {
    const { db, user, lobby } = setup(t);
    user("organizador");
    lobby("evento");
    db.exec("INSERT INTO participaciones VALUES ('evento', 'organizador', '2099-12-01', 'PENDIENTE', 0)");
    assert.throws(() => db.exec("UPDATE usuarios SET rol = 'NO_EXISTE'"), /CHECK constraint/);
    db.prepare(read("sql/002_admin_roles.sql")).run({ rol: "REVISOR", firebase_uid: "organizador" });
    assert.equal(db.prepare("SELECT rol FROM usuarios").get().rol, "REVISOR");
    db.exec(read("sql/003_test_reset.sql"));
    assert.equal(db.prepare("SELECT COUNT(*) AS n FROM categorias").get().n, 1);
    assert.equal(db.prepare("SELECT COUNT(*) AS n FROM usuarios").get().n, 0);
    assert.deepEqual(db.prepare("PRAGMA foreign_key_check").all(), []);
    assert.equal(db.prepare("PRAGMA integrity_check").get().integrity_check, "ok");
});
