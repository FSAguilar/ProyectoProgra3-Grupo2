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

function fechaValida(s) {
    if (
        typeof s !== "string" ||
        !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}$/.test(s)
    ) return false;

    const ms = Date.parse(s + "-04:00");

    return Number.isFinite(ms) &&
        new Date(ms - 4 * 3600000)
            .toISOString().slice(0, 19) === s &&
        ms > Date.now();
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

// Validacion de identificadores
if (
    !str(q.lobbyId) ||
    !str(q.usuarioId) ||
    !str(q.participanteId)
) {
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

    // 1. Comprobar al organizador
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

    // 2. Comprobar el lobby
    const l = await one(
        "SELECT * FROM lobbies WHERE id = ?",
        q.lobbyId
    );

    if (!l) {
        return fail(
            "LOBBY_NOT_FOUND",
            "Lobby inexistente"
        );
    }

    if (l.organizadorId !== q.usuarioId) {
        return fail(
            "FORBIDDEN",
            "Solo el organizador puede resolver solicitudes"
        );
    }

    // 3. Comprobar la participacion
    const p = await one(`
        SELECT estado
        FROM participaciones
        WHERE lobbyId = ?
        AND usuarioId = ?
    `, q.lobbyId, q.participanteId);

    if (!p) {
        return fail(
            "PARTICIPATION_NOT_FOUND",
            "Participacion inexistente"
        );
    }

    if (p.estado !== "PENDIENTE") {
        return fail(
            "INVALID_STATE",
            "La participacion no esta pendiente"
        );
    }

    // 4. Validaciones para aprobar
    let n = 0;

    if (d.aprobar) {

        if (l.estado === "LLENO") {
            return fail(
                "LOBBY_FULL",
                "No quedan cupos"
            );
        }

        if (l.estado !== "ACTIVO") {
            return fail(
                "INVALID_STATE",
                "El lobby no admite aprobaciones"
            );
        }

        if (
            l.zonaId !== "America/La_Paz" ||
            !fechaValida(l.fechaHora)
        ) {
            return fail(
                "INVALID_DATE",
                "Evento vencido o fecha no admitida"
            );
        }

        const participante = await actor(q.participanteId);

        if (!participante) {
            return fail(
                "USER_NOT_FOUND",
                "Participante inexistente"
            );
        }

        if (participante.estado !== "ACTIVA") {
            return fail(
                "USER_INACTIVE",
                "Cuenta del participante inactiva"
            );
        }

        const c = await one(`
            SELECT requiereVerificacionEdad
            FROM categorias
            WHERE id = ?
        `, l.categoriaId);

        if (!c) {
            return fail(
                "CATEGORY_NOT_FOUND",
                "Categoria inexistente"
            );
        }

        if (c.requiereVerificacionEdad !== 0) {
            return fail(
                "AGE_VERIFICATION_REQUIRED",
                "Categoria requiere verificacion de edad"
            );
        }

        n = (await one(`
            SELECT COUNT(*) AS n
            FROM participaciones
            WHERE lobbyId = ?
            AND estado = 'CONFIRMADA'
        `, q.lobbyId)).n;

        if (n >= l.cupoMaximo) {
            return fail(
                "LOBBY_FULL",
                "No quedan cupos"
            );
        }

    } else {

        // Se permite rechazar solicitudes
        // incluso cuando el lobby esta lleno.
        if (!["ACTIVO", "LLENO"].includes(l.estado)) {
            return fail(
                "INVALID_STATE",
                "El lobby no admite rechazos"
            );
        }
    }

    // 5. Resolver la solicitud
    const nuevoEstado = d.aprobar
        ? "CONFIRMADA"
        : "RECHAZADA";

    const rows = await sql(`
        UPDATE participaciones
        SET estado = ?
        WHERE lobbyId = ?
        AND usuarioId = ?
        AND estado = 'PENDIENTE'
        RETURNING *
    `,
        nuevoEstado,
        q.lobbyId,
        q.participanteId
    );

    if (rows.length !== 1) {
        throw new Error("Resolucion inconsistente");
    }

    // 6. Actualizar el estado del lobby
    // si se ha ocupado el ultimo cupo.
    if (d.aprobar && n + 1 >= l.cupoMaximo) {
        await sql(`
            UPDATE lobbies
            SET estado = 'LLENO'
            WHERE id = ?
        `, q.lobbyId);
    }

    return ok(
        "UPDATED",
        d.aprobar
            ? "Solicitud aprobada"
            : "Solicitud rechazada",
        rows[0]
    );
});
