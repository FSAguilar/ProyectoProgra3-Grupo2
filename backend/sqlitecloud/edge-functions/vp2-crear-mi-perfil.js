const name = vp2Name(datos.nombre);
if (!name) return vp2Result(400, "INVALID_DATA", "nombre debe tener entre 2 y 80 caracteres");
const [created] = await connection.sql(
    `INSERT INTO usuarios(id, nombre, email, reputacionKarma, estado, rol)
     VALUES(?, ?, ?, 0, 'ACTIVA', 'USUARIO')
     ON CONFLICT(id) DO NOTHING RETURNING ${PROFILE_FIELDS}`,
    auth.uid, name, auth.email,
);
if (created) return vp2Result(201, "CREATED", "Perfil creado", created);
const existing = await vp2Profile(auth.uid);
return existing
    ? vp2Result(200, "OK", "Perfil existente", existing)
    : vp2Result(503, "PROFILE_UNAVAILABLE", "Perfil no disponible");
