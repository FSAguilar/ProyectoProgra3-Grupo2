
/**
 * VamosPues API
 * Recupera los lobbies disponibles en Explorar.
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


const sql = (s, ...args) => connection.sql(s, ...args);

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
        l.estado,
        l.latitud,
        l.longitud,
        l.nombreLugar,
        c.nombre AS categoria,
        u.nombre AS organizador,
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
    WHERE l.visibilidad = 'PUBLICO'
    AND l.estado = 'ACTIVO'
    ORDER BY l.fechaHora ASC
`);

return ok(
    "OK",
    "Lobbies publicos activos consultados",
    result
);
