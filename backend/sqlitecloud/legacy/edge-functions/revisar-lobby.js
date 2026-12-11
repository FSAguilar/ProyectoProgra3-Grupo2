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

const str = v =>
    typeof v === "string" && v.trim().length > 0;

const sql = (s, ...args) =>
    connection.sql(s, ...args);

const one = async (s, ...args) =>
    (await sql(s, ...args))[0] ?? null;

async function actor(id) {
    return one(
        "SELECT id, estado FROM usuarios WHERE id = ?",
        id
    );
}

// Usar solo despues de superar las pruebas de transacciones.
async function tx(work) {
    await sql("BEGIN IMMEDIATE");

    try {
        const response = await work();

        await sql(
            response.data.success ? "COMMIT" : "ROLLBACK"
        );

        return response;

    } catch (e) {
        try {
            await sql("ROLLBACK");
        } catch (_) {}

        throw new Error("Error interno de persistencia");
    }
}

if (!str(q.id) || !str(q.usuarioId)) {
    return fail(
        "MISSING_PARAMS",
        "Faltan identificadores"
    );
}

if (typeof d.aprobar !== "boolean") {
    return fail(
        "INVALID_DATA",
        "aprobar debe ser un booleano"
    );
}

return tx(async () => {

    const u = await actor(q.usuarioId);

    if (!u) {
        return fail(
            "USER_NOT_FOUND",
            "Usuario inexistente"
        );
    }

    if (u.estado !== "ACTIVA") {
        return fail(
            "USER_INACTIVE",
            "Cuenta inactiva"
        );
    }

    if (u.id !== "revisor-local-prueba") {
        return fail(
            "FORBIDDEN",
            "Usuario sin permisos de revision"
        );
    }

    const l = await one(
        "SELECT id, titulo, estado FROM lobbies WHERE id = ?",
        q.id
    );

    if (!l) {
        return fail(
            "LOBBY_NOT_FOUND",
            "Lobby inexistente"
        );
    }

    if (l.estado !== "PENDIENTE_MODERACION") {
        return fail(
            "INVALID_STATE",
            "El lobby no esta pendiente de moderacion"
        );
    }

    const nuevoEstado = d.aprobar
        ? "ACTIVO"
        : "BLOQUEADO";

    const rows = await sql(`
        UPDATE lobbies
        SET estado = ?
        WHERE id = ?
        AND estado = 'PENDIENTE_MODERACION'
        RETURNING id, titulo, estado
    `, nuevoEstado, q.id);

    if (rows.length !== 1) {
        throw new Error("Revision inconsistente");
    }

    return ok(
        "UPDATED",
        d.aprobar ? "Lobby aprobado" : "Lobby rechazado",
        rows[0]
    );
});
