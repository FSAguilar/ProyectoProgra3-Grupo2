
/**
 * VamosPues API
 * Consulta los lobbies creados y participados
 * por un usuario.
 */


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

const sql = (s, ...args) =>
    connection.sql(s, ...args);

async function one(s, ...args) {
    const rows = await sql(s, ...args);
    return rows[0] ?? null;
}

const usuarioId = request.params.usuarioId;

if (
    typeof usuarioId !== "string" ||
    !usuarioId.trim()
) {
    return fail(
        "MISSING_PARAMS",
        "Falta usuarioId"
    );
}

const usuario = await one(`
    SELECT id, estado
    FROM usuarios
    WHERE id = ?
`, usuarioId);

if (!usuario) {
    return fail(
        "USER_NOT_FOUND",
        "El usuario no existe"
    );
}

const result = await sql(`
    SELECT
        l.id,
        l.organizadorId,
        l.categoriaId,
        l.titulo,
        l.descripcion,
        l.fechaHora,
        l.zonaId,
        l.cupoMaximo,
        l.tipoAcceso,
        l.visibilidad,
        l.nivel,
        l.estado, l.canceladoEn,
        c.nombre AS categoria,
        u.nombre AS organizador,

        CASE
            WHEN l.organizadorId = ? THEN 1
            ELSE 0
        END AS esOrganizador,

        (
            SELECT p.estado
            FROM participaciones p
            WHERE p.lobbyId = l.id
            AND p.usuarioId = ?
        ) AS estadoParticipacion,

        (
            SELECT COUNT(*)
            FROM participaciones p
            WHERE p.lobbyId = l.id
            AND p.estado = 'CONFIRMADA'
        ) AS participantesConfirmados

    FROM lobbies l

    INNER JOIN categorias c
        ON c.id = l.categoriaId

    INNER JOIN usuarios u
        ON u.id = l.organizadorId

    WHERE l.organizadorId = ?

    OR EXISTS (
        SELECT 1
        FROM participaciones p
        WHERE p.lobbyId = l.id
        AND p.usuarioId = ?
    )

    ORDER BY l.fechaHora ASC

`,
    usuarioId,
    usuarioId,
    usuarioId,
    usuarioId
);

return ok(
    "OK",
    "Mis lobbies consultados",
    result
);
