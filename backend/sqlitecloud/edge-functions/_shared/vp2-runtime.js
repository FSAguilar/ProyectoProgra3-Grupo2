const VP2_ROLES = ["USUARIO", "REVISOR", "ADMINISTRADOR"];
const VP2_STATES = ["ACTIVA", "SUSPENDIDA", "BANEADA"];
const PROFILE_FIELDS = "id, nombre, email, reputacionKarma, estado, rol";

async function vp2Transaction(write, handler) {
    let started = false;
    try {
        await connection.sql(write ? "BEGIN IMMEDIATE" : "BEGIN");
        started = true;
        const result = await handler();
        await connection.sql(result.data.success ? "COMMIT" : "ROLLBACK");
        return result;
    } catch (_) {
        if (started) {
            try { await connection.sql("ROLLBACK"); } catch (_) {}
        }
        return vp2Result(503, "SERVICE_UNAVAILABLE", "Operación temporalmente no disponible");
    }
}

async function vp2Profile(uid) {
    const [profile] = await connection.sql(`SELECT ${PROFILE_FIELDS} FROM usuarios WHERE id = ?`, uid);
    if (profile && (!VP2_ROLES.includes(profile.rol) || !VP2_STATES.includes(profile.estado))) {
        throw new Error("Invalid profile");
    }
    return profile;
}

function vp2ProfileMissing() {
    return vp2Result(404, "USER_NOT_FOUND", "Perfil inexistente");
}

async function vp2RequireActive(uid, roles = VP2_ROLES) {
    const user = await vp2Profile(uid);
    if (!user) return vp2ProfileMissing();
    if (user.estado !== "ACTIVA") return vp2Result(403, "USER_INACTIVE", "Cuenta inactiva");
    if (!roles.includes(user.rol)) return vp2Result(403, "FORBIDDEN", "Permiso insuficiente");
    return null;
}

function vp2Name(value) {
    const name = typeof value === "string" ? value.trim() : "";
    return name.length >= 2 && name.length <= 80 ? name : null;
}

async function vp2UpdateLobbyData(datos, uid) {
    const [current] = await connection.sql(
        "SELECT organizadorId, fechaHora, zonaId, latitud, longitud, nombreLugar, direccion, referencia FROM lobbies WHERE id = ?",
        datos.id ?? null,
    );
    if (!current) return vp2Result(404, "LOBBY_NOT_FOUND", "Lobby inexistente");
    if (current.organizadorId !== uid) return vp2Result(403, "FORBIDDEN", "Solo el organizador puede editar");
    for (const field of ["fechaHora", "zonaId", "latitud", "longitud", "nombreLugar", "direccion", "referencia"]) {
        if (!Object.hasOwn(datos, field)) datos[field] = current[field];
    }
    return null;
}
