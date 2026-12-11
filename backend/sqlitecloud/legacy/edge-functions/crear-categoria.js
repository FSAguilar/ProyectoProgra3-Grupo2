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
const str = v => typeof v === "string" && v.trim().length > 0;
const sql = (s, ...args) => connection.sql(s, ...args);
const one = async (s, ...args) => (await sql(s, ...args))[0] ?? null;

if(!str(d.id)||!str(d.nombre)||![0,1].includes(d.requiereVerificacionEdad)) return fail("INVALID_DATA", "Datos invalidos");
const rows=await sql("INSERT INTO categorias(id,nombre,requiereVerificacionEdad) VALUES(?,?,?) ON CONFLICT(id) DO NOTHING RETURNING id, nombre, requiereVerificacionEdad",d.id,d.nombre.trim(),d.requiereVerificacionEdad);
if(!rows.length) return fail("ALREADY_EXISTS", "Identificador duplicado");
return ok("CREATED", "Categoria creado",rows[0]);