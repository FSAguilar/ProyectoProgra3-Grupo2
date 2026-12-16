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
    db.exec(read("sql/004_mensajes.sql"));
    db.exec(read("sql/005_ciclo_lobby.sql"));
    db.exec(read("sql/006_reportes.sql"));

    function user(id, rol = "USUARIO", estado = "ACTIVA") {
        db.prepare("INSERT INTO usuarios VALUES (?, ?, ?, 0, ?, ?)").run(id, id, `${id}@example.test`, estado, rol);
    }

    function lobby(id, { owner = "organizador", status = "ACTIVO", capacity = 1,
        access = "AUTOMATICO", visibility = "PUBLICO" } = {}) {
        db.prepare(`INSERT INTO lobbies (id, organizadorId, categoriaId, titulo, descripcion, fechaHora, zonaId, cupoMaximo, tipoAcceso, visibilidad, codigoInvitacion, nivel, estado, latitud, longitud, nombreLugar, direccion, referencia) VALUES (?, ?, 'cat', 'Título', 'Descripción',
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
    assert.equal((await invoke("revisar-lobby", "administrador", { id: "rechazable", aprobar: false })).data.code, "INVALID_DATA");
    assert.equal((await invoke("revisar-lobby", "administrador", {
        id: "rechazable", aprobar: false, motivo: "Revisar el punto de encuentro",
    })).data.payload.estado, "BLOQUEADO");
    assert.equal((await invoke("get-lobby", "organizador", { id: "rechazable" })).data.payload.motivoRechazo,
        "Revisar el punto de encuentro");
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

test("editar un lobby aprobado conserva su historial y exige una nueva aprobación", async (t) => {
    const { db, user, lobby, invoke } = setup(t);
    user("organizador");
    user("participante");
    user("revisor", "REVISOR");
    lobby("editado", { status: "PENDIENTE_MODERACION", capacity: 2 });

    const id = "editado";
    const editar = (datos = {}) => invoke("actualizar-lobby", "organizador", {
        id, categoriaId: "cat", titulo: "Título", descripcion: "Descripción", cupoMaximo: 2,
        tipoAcceso: "AUTOMATICO", visibilidad: "PUBLICO", nivel: "PRINCIPIANTE", ...datos,
    });
    const aprobar = () => invoke("revisar-lobby", "revisor", { id, aprobar: true });
    const explorar = async () => (await invoke("get-lobbies-publicos-activos", "participante")).data.payload.map(l => l.id);

    assert.equal((await aprobar()).data.payload.estado, "ACTIVO");
    assert.equal((await invoke("crear-participacion", "participante", { lobbyId: id })).data.payload.estado, "CONFIRMADA");
    assert.equal((await invoke("enviar-mensaje", "participante", {
        lobbyId: id, mensajeId: chatId(91), texto: "Historial que debe conservarse",
    })).status, 201);
    assert.deepEqual(await explorar(), [id]);

    const antes = db.prepare("SELECT * FROM participaciones WHERE lobbyId = ?").all(id);
    const original = db.prepare("SELECT * FROM lobbies WHERE id = ?").get(id);
    assert.equal((await editar({ titulo: "  Título  ", estado: "LLENO" })).data.payload.estado, "ACTIVO");
    assert.deepEqual(db.prepare("SELECT * FROM lobbies WHERE id = ?").get(id), original);

    assert.equal((await editar({ descripcion: "Descripción corregida" })).data.payload.estado, "PENDIENTE_MODERACION");
    assert.deepEqual(await explorar(), []);
    assert.deepEqual(db.prepare("SELECT * FROM participaciones WHERE lobbyId = ?").all(id), antes);
    assert.equal(db.prepare("SELECT texto FROM mensajes WHERE lobbyId = ?").get(id).texto, "Historial que debe conservarse");

    assert.equal((await aprobar()).data.payload.estado, "ACTIVO");
    assert.deepEqual(await explorar(), [id]);
    assert.equal((await invoke("get-mensajes", "participante", { lobbyId: id })).data.payload.mensajes[0].id, chatId(91));
});

test("volver a aprobar respeta el cupo actual y las transiciones automáticas no envían a revisión", async (t) => {
    const { db, user, lobby, invoke } = setup(t);
    user("organizador");
    user("participante");
    user("revisor", "REVISOR");
    const id = "capacidad";
    lobby(id);
    const unirse = () => invoke("crear-participacion", "participante", { lobbyId: id });
    const cancelarInscripcion = () => invoke("actualizar-participacion", "participante", { lobbyId: id });
    const estado = () => db.prepare("SELECT estado FROM lobbies WHERE id = ?").get(id).estado;
    const editar = (titulo) => invoke("actualizar-lobby", "organizador", {
        id, categoriaId: "cat", titulo, descripcion: "Descripción", cupoMaximo: 1,
        tipoAcceso: "AUTOMATICO", visibilidad: "PUBLICO", nivel: "PRINCIPIANTE",
    });
    const aprobar = () => invoke("revisar-lobby", "revisor", { id, aprobar: true });

    assert.equal((await unirse()).status, 201);
    assert.equal(estado(), "LLENO");
    assert.equal((await editar("Título")).data.payload.estado, "LLENO");
    assert.equal((await editar("Edición con el lobby lleno")).data.payload.estado, "PENDIENTE_MODERACION");
    assert.equal((await aprobar()).data.payload.estado, "LLENO");
    assert.equal((await cancelarInscripcion()).status, 200);
    assert.equal(estado(), "ACTIVO");
    const reincorporacion = await unirse();
    assert.equal(reincorporacion.status, 200);
    assert.equal(reincorporacion.data.payload.estado, "CONFIRMADA");
    assert.equal((await editar("Segunda edición")).data.payload.estado, "PENDIENTE_MODERACION");
    assert.equal((await cancelarInscripcion()).status, 200);
    assert.equal(estado(), "PENDIENTE_MODERACION");
    assert.equal((await aprobar()).data.payload.estado, "ACTIVO");

    for (const prohibido of ["EN_PROCESO", "FINALIZADO"]) {
        db.prepare("UPDATE lobbies SET estado = ? WHERE id = ?").run(prohibido, id);
        assert.equal((await editar("Edición no permitida")).data.code, "INVALID_STATE");
        assert.equal(estado(), prohibido);
    }
    db.prepare("UPDATE lobbies SET estado = 'BLOQUEADO', canceladoEn = ? WHERE id = ?")
        .run("2026-12-15T00:00:00.000Z", id);
    assert.equal((await editar("Edición no permitida")).data.code, "INVALID_STATE");
    assert.equal(estado(), "BLOQUEADO");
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

function prepararChat(t) {
    const f = setup(t);
    const { db, user, lobby } = f;
    const esquema = () => db.prepare("SELECT name, sql FROM sqlite_schema WHERE tbl_name <> 'mensajes' ORDER BY name").all();
    const antes = esquema();
    db.exec(read("sql/004_mensajes.sql"));
    db.exec(read("sql/004_mensajes.sql"));
    assert.deepEqual(esquema(), antes);
    for (const [id, rol, estado] of [
        ["organizador"], ["confirmado"], ["pendiente"], ["rechazado"], ["cancelado"],
        ["revisor", "REVISOR"], ["administrador", "ADMINISTRADOR"], ["ajeno"],
        ["suspendido", "USUARIO", "SUSPENDIDA"], ["baneado", "USUARIO", "BANEADA"],
    ]) user(id, rol, estado);
    lobby("chat", { visibility: "PRIVADO", capacity: 1 });
    lobby("otro", { capacity: 6 });
    lobby("borrable");
    lobby("inactivos", { capacity: 2 });
    for (const [id, estado] of [
        ["confirmado", "CONFIRMADA"], ["pendiente", "PENDIENTE"],
        ["rechazado", "RECHAZADA"], ["cancelado", "CANCELADA"],
    ]) db.prepare("INSERT INTO participaciones VALUES ('chat', ?, '2099-12-01T00:00:00.000Z', ?, 0)").run(id, estado);
    db.exec("INSERT INTO participaciones VALUES ('inactivos', 'suspendido', '', 'CONFIRMADA', 0), ('inactivos', 'baneado', '', 'CONFIRMADA', 0)");
    db.exec("INSERT INTO participaciones VALUES ('borrable', 'confirmado', '', 'CONFIRMADA', 0)");
    return f;
}

function chatId(n) {
    return "12345678-1234-4abc-8abc-" + String(n).padStart(12, "0");
}

test("chat centraliza el umbral y valida cuenta, membresía y finalización", async (t) => {
    const { db, invoke } = prepararChat(t);
    const leer = (uid, datos = {}, opts) => invoke("get-mensajes", uid, { lobbyId: "chat", ...datos }, opts);
    const enviar = (uid, datos = {}) => invoke("enviar-mensaje", uid, {
        lobbyId: "chat", mensajeId: chatId(1), texto: "Hola", ...datos,
    });
    assert.equal((await leer("confirmado")).data.payload.minimoConfirmados, 1);
    for (const uid of ["pendiente", "rechazado", "cancelado", "revisor", "administrador", "ajeno"]) {
        assert.equal((await leer(uid)).data.code, "FORBIDDEN");
        assert.equal((await enviar(uid)).data.code, "FORBIDDEN");
    }
    for (const uid of ["suspendido", "baneado"]) {
        assert.equal((await leer(uid, { lobbyId: "inactivos" })).data.code, "USER_INACTIVE");
        assert.equal((await enviar(uid, { lobbyId: "inactivos" })).data.code, "USER_INACTIVE");
    }
    assert.equal((await leer("ausente")).data.code, "USER_NOT_FOUND");
    assert.equal((await leer("confirmado", {}, { token: "inválido" })).data.code, "UNAUTHENTICATED");
    assert.equal((await leer("confirmado", {}, { token: token("confirmado", { email_verified: false }) })).data.code,
        "EMAIL_NOT_VERIFIED");
    assert.equal((await leer("confirmado", { lobbyId: "otro" })).data.code, "FORBIDDEN");
    const sinCupo = await leer("organizador", { lobbyId: "otro" });
    assert.equal(sinCupo.data.payload.minimoConfirmados, 1);
    assert.equal(sinCupo.data.payload.confirmados, 0);
    assert.equal(sinCupo.data.payload.motivoBloqueo, "MINIMO");
    assert.equal((await enviar("organizador", { lobbyId: "otro" })).data.code, "CHAT_BLOCKED");
    db.exec("DELETE FROM participaciones WHERE lobbyId = 'borrable'");
    db.exec("INSERT INTO participaciones VALUES ('borrable', 'organizador', '', 'CONFIRMADA', 0)");
    assert.equal((await leer("organizador", { lobbyId: "borrable" })).data.payload.acceso, "BLOQUEADO");

    assert.equal((await enviar("confirmado")).status, 201);
    assert.equal((await enviar("organizador", { mensajeId: chatId(2) })).status, 201);
    db.exec("UPDATE lobbies SET estado = 'BLOQUEADO' WHERE id = 'chat'");
    const bloqueado = (await leer("organizador")).data.payload;
    assert.equal(bloqueado.acceso, "BLOQUEADO");
    assert.equal(bloqueado.motivoBloqueo, "ESTADO");
    assert.equal(bloqueado.mensajes.length, 0);
    db.exec("UPDATE lobbies SET estado = 'FINALIZADO' WHERE id = 'chat'");
    const finalizado = (await leer("confirmado")).data.payload;
    assert.equal(finalizado.acceso, "SOLO_LECTURA");
    assert.equal(finalizado.mensajes.length, 2);
    assert.equal((await enviar("confirmado")).data.code, "CHAT_READ_ONLY");
    db.exec("UPDATE participaciones SET estado = 'CANCELADA' WHERE usuarioId = 'confirmado'");
    assert.equal((await leer("confirmado")).data.code, "FORBIDDEN");
    assert.equal((await enviar("confirmado")).data.code, "FORBIDDEN");
    db.exec("DELETE FROM lobbies WHERE id = 'chat'");
    assert.equal((await leer("organizador")).data.code, "LOBBY_NOT_FOUND");
    assert.equal(db.prepare("SELECT COUNT(*) AS n FROM mensajes").get().n, 0);
    assert.equal(db.prepare("PRAGMA foreign_key_check('mensajes')").all().length, 0);
});

test("chat valida texto, conserva el autor y aplica idempotencia y frecuencia", async (t) => {
    const { db, invoke } = prepararChat(t);
    const enviar = (n, texto, uid = "confirmado") => invoke("enviar-mensaje", uid, {
        lobbyId: "chat", mensajeId: chatId(n), texto, autorId: "ajeno", fechaHora: "falsa",
    });
    for (const texto of [" \n\t ", "😀".repeat(2001), "Hola\u0000", "\uD800"]) {
        assert.equal((await enviar(1, texto)).data.code, "INVALID_MESSAGE");
    }
    const creado = await enviar(1, "  Hola  ");
    assert.equal(creado.status, 201);
    assert.equal(creado.data.payload.autorId, "confirmado");
    assert.equal(creado.data.payload.nombreAutor, "confirmado");
    assert.equal(creado.data.payload.texto, "Hola");
    assert.match(creado.data.payload.fechaHora, /^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d\.\d{3}Z$/);
    for (const campo of ["email", "firebaseToken", "rol"]) assert.ok(!Object.hasOwn(creado.data.payload, campo));
    const repetido = await enviar(1, "Hola");
    assert.equal(repetido.status, 200);
    assert.deepEqual(repetido.data.payload, creado.data.payload);
    assert.equal((await enviar(1, "Otro texto")).data.code, "ALREADY_EXISTS");
    assert.equal((await enviar(1, "Hola", "organizador")).data.code, "ALREADY_EXISTS");
    const mismoUidOtroLobby = await invoke("enviar-mensaje", "confirmado", {
        lobbyId: "borrable", mensajeId: chatId(1), texto: "Hola",
    });
    assert.equal(mismoUidOtroLobby.data.code, "ALREADY_EXISTS");
    for (let id = 2; id <= 10; id++) assert.equal((await enviar(id, "😀".repeat(2000))).status, 201);
    assert.equal((await enviar(11, "Otro")).data.code, "RATE_LIMITED");
    assert.equal((await enviar(1, "Hola")).status, 200);
    assert.equal(db.prepare("SELECT COUNT(*) AS n FROM mensajes").get().n, 10);
    assert.throws(() => db.prepare("UPDATE mensajes SET autorId = 'ausente'").run());
    assert.throws(() => db.prepare("UPDATE mensajes SET texto = char(9)").run());
});

test("chat pagina en ambas direcciones y mantiene el orden cuando el reloj empata", async (t) => {
    const { invoke, db } = prepararChat(t);
    for (const id of [9, 8, 7, 6, 5]) {
        assert.equal((await invoke("enviar-mensaje", "organizador", {
            lobbyId: "chat", mensajeId: chatId(id), texto: "Mensaje " + id,
        })).status, 201);
    }
    const leer = async (datos) => (await invoke("get-mensajes", "confirmado", { lobbyId: "chat", ...datos })).data.payload;
    const ids = (pagina) => Array.from(pagina.mensajes, (mensaje) => mensaje.id);
    const reciente = await leer({ limit: 2 });
    assert.deepEqual(ids(reciente), [chatId(6), chatId(5)]);
    assert.equal(reciente.hayMas, true);
    const anterior = await leer({ limit: 2, antes: reciente.cursorAnterior });
    assert.deepEqual(ids(anterior), [chatId(8), chatId(7)]);
    assert.deepEqual(ids(await leer({ limit: 2, antes: anterior.cursorAnterior })), [chatId(9)]);
    const nuevos = await leer({ limit: 2, despues: anterior.cursorAnterior });
    assert.deepEqual(ids(nuevos), [chatId(7), chatId(6)]);
    assert.equal(nuevos.hayMas, true);
    assert.deepEqual(ids(await leer({ despues: reciente.cursorNuevo })), []);
    db.prepare("UPDATE mensajes SET fechaHora = '2099-12-01T00:00:00.000Z' WHERE id = ?").run(chatId(5));
    const empate = await invoke("enviar-mensaje", "organizador", {
        lobbyId: "chat", mensajeId: chatId(4), texto: "Nuevo",
    });
    assert.equal(empate.data.payload.fechaHora, "2099-12-01T00:00:00.001Z");
    const datos = { lobbyId: "chat", antes: reciente.cursorAnterior, despues: reciente.cursorNuevo };
    assert.equal((await invoke("get-mensajes", "confirmado", datos)).data.code, "INVALID_DATA");
});

test("cancelación y umbral conservan el historial y reactivan los envíos", async (t) => {
    const { db, invoke } = prepararChat(t);
    const datos = { lobbyId: "chat" };
    const leer = async (uid) => (await invoke("get-mensajes", uid, datos)).data;
    const enviar = (uid, n) => invoke("enviar-mensaje", uid, { ...datos, mensajeId: chatId(n), texto: "Mensaje " + n });
    assert.equal((await leer("organizador")).payload.organizadorId, "organizador");
    assert.equal((await enviar("confirmado", 21)).status, 201);
    db.exec("UPDATE participaciones SET estado = 'CANCELADA' WHERE lobbyId = 'chat' AND usuarioId = 'confirmado'");
    assert.equal((await leer("organizador")).payload.acceso, "SOLO_LECTURA");
    assert.equal((await leer("organizador")).payload.mensajes.length, 1);
    assert.equal((await enviar("organizador", 22)).data.code, "CHAT_BLOCKED");
    assert.equal((await leer("confirmado")).code, "FORBIDDEN");
    db.exec("UPDATE participaciones SET estado = 'CONFIRMADA' WHERE lobbyId = 'chat' AND usuarioId = 'pendiente'");
    assert.equal((await leer("pendiente")).payload.acceso, "ACTIVO");
    for (const estado of ["LLENO", "EN_PROCESO"]) {
        db.prepare("UPDATE lobbies SET estado = ? WHERE id = 'chat'").run(estado);
        assert.equal((await leer("pendiente")).payload.acceso, "ACTIVO");
    }
    assert.equal((await enviar("pendiente", 22)).status, 201);
    assert.equal((await invoke("cancelar-lobby", "ajeno", { id: "chat", usuarioId: "organizador" })).status, 403);
    assert.equal((await invoke("cancelar-lobby", "organizador", { id: "chat" })).status, 200);
    const cancelado = (await leer("pendiente")).payload;
    assert.equal(cancelado.acceso, "SOLO_LECTURA");
    assert.equal(cancelado.motivoBloqueo, "CANCELADO");
    assert.equal(cancelado.mensajes.length, 2);
    assert.equal((await enviar("pendiente", 23)).data.code, "CHAT_READ_ONLY");
    assert.equal((await leer("ajeno")).code, "FORBIDDEN");
});

test("eliminación propia comprueba dependencias de chat incluso tras una baja", async (t) => {
    const { db, lobby, invoke } = prepararChat(t);
    lobby("vacio");
    assert.equal((await invoke("eliminar-lobby", "ajeno", { id: "vacio", usuarioId: "organizador" })).status, 403);
    assert.equal((await invoke("eliminar-lobby", "organizador", { id: "vacio" })).status, 200);
    assert.equal((await invoke("get-mensajes", "organizador", { lobbyId: "vacio" })).data.code, "LOBBY_NOT_FOUND");
    assert.equal((await invoke("eliminar-lobby", "organizador", { id: "borrable" })).data.code, "HAS_DEPENDENCIES");
    assert.equal((await invoke("enviar-mensaje", "confirmado", { lobbyId: "borrable", mensajeId: chatId(31), texto: "Historial" })).status, 201);
    db.exec("DELETE FROM participaciones WHERE lobbyId = 'borrable'");
    assert.equal((await invoke("eliminar-lobby", "organizador", { id: "borrable" })).data.code, "HAS_DEPENDENCIES");
    assert.equal(db.prepare("SELECT count(*) AS total FROM mensajes WHERE lobbyId = 'borrable'").get().total, 1);
});

test("perfil contextual no revela datos privados y requiere vínculo con el lobby", async (t) => {
    const { invoke } = prepararChat(t);
    const consulta = (uid, usuarioId) => invoke("get-perfil-publico", uid, { lobbyId: "chat", usuarioId });
    assert.equal((await consulta("ajeno", "confirmado")).status, 403);
    assert.equal((await consulta("organizador", "ajeno")).status, 404);
    const autorizado = (await consulta("organizador", "pendiente")).data.payload;
    assert.deepEqual(Object.keys(autorizado).sort(),
        ["id","nombre","reputacionKarma","estadoParticipacion","lobbiesOrganizados","actividadesCompletadas"].sort());
    assert.equal(autorizado.estadoParticipacion, "PENDIENTE");
});

test("reportar lobbies respeta visibilidad, frecuencia y conservación de la evidencia", async (t) => {
    const { db, lobby, invoke } = prepararChat(t);
    const reportar = (contenidoId, extra = {}) => invoke("crear-reporte", "ajeno", {
        tipo: "LOBBY", motivo: "OTRO", contenidoId, ...extra,
    });
    assert.equal((await reportar("chat")).status, 404);
    assert.equal((await reportar("borrable", { detalle: " ".repeat(501) })).status, 400);
    for (let indice = 0; indice < 11; indice++) lobby("publico-" + indice);
    for (let indice = 0; indice < 10; indice++) assert.equal((await reportar("publico-" + indice)).status, 201);
    assert.equal((await reportar("publico-10")).data.code, "RATE_LIMITED");
    assert.equal((await invoke("eliminar-lobby", "organizador", { id: "publico-0" })).data.code, "HAS_DEPENDENCIES");
    const lista = (await invoke("get-reportes", "administrador")).data.payload;
    assert.equal(lista.reportes.length, 10);
    assert.equal(lista.siguiente, null);
    assert.ok(lista.reportes.every(reporte => !Object.hasOwn(reporte, "denuncianteId") && !Object.hasOwn(reporte, "evidencia")));
    assert.deepEqual(db.prepare("PRAGMA foreign_key_check").all(), []);
});

test("reportes aíslan la evidencia, deduplican y limitan la resolución al administrador", async (t) => {
    const { db, invoke } = prepararChat(t);
    const mensajeId = chatId(41);
    assert.equal((await invoke("enviar-mensaje", "organizador", { lobbyId: "chat", mensajeId, texto: "Contenido de prueba" })).status, 201);
    const datos = { tipo: "MENSAJE", contenidoId: mensajeId, motivo: "ACOSO", detalle: "Detalle",
        autorId: "ajeno", evidencia: "No se debe almacenar este valor" };
    const crear = (uid, campos = {}) => invoke("crear-reporte", uid, { ...datos, ...campos });
    assert.equal((await crear("confirmado", { motivo: "INVENTADO" })).status, 400);
    assert.equal((await crear("ajeno")).status, 403);
    const enviado = await crear("confirmado");
    assert.equal(enviado.status, 201);
    const id = enviado.data.payload.id;
    assert.equal((await crear("confirmado")).data.code, "ALREADY_EXISTS");
    assert.equal((await invoke("get-reportes", "revisor")).status, 403);
    assert.equal((await invoke("get-reporte", "confirmado", { id })).status, 403);
    assert.equal((await invoke("get-reportes", "administrador")).data.payload.reportes[0].id, id);
    db.prepare("DELETE FROM mensajes WHERE id = ?").run(mensajeId);
    const detalle = (await invoke("get-reporte", "administrador", { id })).data.payload;
    assert.equal(detalle.evidencia, "Contenido de prueba");
    assert.ok(!Object.hasOwn(detalle, "denuncianteId"));
    const decision = { id, accion: "DESCARTAR", motivo: "Revisión de prueba" };
    assert.equal((await invoke("resolver-reporte", "revisor", decision)).status, 403);
    assert.equal((await invoke("resolver-reporte", "administrador", decision)).data.payload.estado, "DESCARTADO");
    assert.equal((await invoke("resolver-reporte", "administrador", decision)).status, 409);
    assert.equal((await invoke("get-reporte", "administrador", { id })).data.payload.motivoResolucion, decision.motivo);
    assert.deepEqual(db.prepare("PRAGMA foreign_key_check").all(), []);
});
