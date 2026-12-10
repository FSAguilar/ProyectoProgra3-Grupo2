const name = vp2Name(datos.nombre);
if (!name) return vp2Result(400, "INVALID_DATA", "nombre debe tener entre 2 y 80 caracteres");
const [updated] = await connection.sql(
    `UPDATE usuarios SET nombre = ? WHERE id = ? RETURNING ${PROFILE_FIELDS}`,
    name, auth.uid,
);
return updated ? vp2Result(200, "UPDATED", "Perfil actualizado", updated) : vp2ProfileMissing();
