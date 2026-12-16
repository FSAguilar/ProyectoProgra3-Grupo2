const campos = "id, tipo, referencia, motivo, creadoEn, estado";
const [cursor] = datos.antes === undefined ? [] : vp2Id(datos.antes)
    ? await connection.sql("SELECT id, creadoEn FROM reportes WHERE id = ?", datos.antes) : [];
if (datos.antes !== undefined && !cursor) return vp2Result(400, "INVALID_DATA", "Cursor inválido");
const filas = cursor
    ? await connection.sql(`SELECT ${campos} FROM reportes WHERE (creadoEn,id) < (?,?) ORDER BY creadoEn DESC,id DESC LIMIT 51`,
        cursor.creadoEn, cursor.id)
    : await connection.sql(`SELECT ${campos} FROM reportes ORDER BY creadoEn DESC,id DESC LIMIT 51`);
return vp2Result(200, "OK", "Reportes consultados", { reportes: filas.slice(0, 50),
    siguiente: filas.length > 50 ? filas[49].id : null });
