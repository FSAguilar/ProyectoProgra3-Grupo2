
/**
 * VamosPues API
 * Consulta los lobbies pendientes de moderacion.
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

const q = request.params ?? {};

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

if (!str(q.usuarioId)) {
    return fail(
        "MISSING_PARAMS",
        "Falta usuarioId"
    );
}

const usuario = await actor(q.usuarioId);

if (!usuario) {
    return fail(
        "USER_NOT_FOUND",
        "El usuario no existe"
    );
}

if (usuario.estado !== "ACTIVA") {
    return fail(
        "USER_INACTIVE",
        "El usuario no esta activo"
    );
}

if (usuario.id !== "revisor-local-prueba") {
    return fail(
        "FORBIDDEN",
        "El usuario no tiene permisos de revision"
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
        l.estado,
        l.latitud,
        l.longitud,
        l.nombreLugar,
        l.direccion,
        l.referencia,
        c.nombre AS categoria,
        u.nombre AS organizador,
        c.requiereVerificacionEdad
    FROM lobbies l

    INNER JOIN categorias c
        ON c.id = l.categoriaId

    INNER JOIN usuarios u
        ON u.id = l.organizadorId

    WHERE l.estado = 'PENDIENTE_MODERACION'

    ORDER BY l.fechaHora ASC
`);

return ok(
    "OK",
    "Lobbies pendientes consultados",
    result
);
