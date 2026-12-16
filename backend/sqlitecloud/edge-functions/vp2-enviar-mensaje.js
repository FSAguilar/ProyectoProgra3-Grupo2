if (!chatIdValido(datos.lobbyId) || typeof datos.mensajeId !== "string") {
    return vp2Result(400, "MISSING_PARAMS", "Lobby e identificador de mensaje requeridos");
}
if (!CHAT_UUID.test(datos.mensajeId) || typeof datos.texto !== "string") {
    return vp2Result(400, "INVALID_MESSAGE", "Mensaje inválido");
}
const texto = datos.texto.trim();
if (!texto || [...texto].length > CHAT_MAXIMO_TEXTO || texto.includes("\u0000") ||
    /[\uD800-\uDFFF]/u.test(texto)) {
    return vp2Result(400, "INVALID_MESSAGE", "Escribe entre 1 y 2000 caracteres válidos");
}
const acceso = await chatAcceso(datos.lobbyId, auth.uid);
if (acceso.error) return acceso.error;
if (acceso.acceso === "BLOQUEADO" || acceso.motivoBloqueo === "MINIMO") return vp2Result(403, "CHAT_BLOCKED", "Chat bloqueado");
if (acceso.acceso === "SOLO_LECTURA") return vp2Result(403, "CHAT_READ_ONLY", "El chat es de solo lectura");

const [existente] = await connection.sql(`${chatSelect} WHERE m.id = ?`, datos.mensajeId);
if (existente) {
    if (existente.lobbyId !== datos.lobbyId || existente.autorId !== auth.uid || existente.texto !== texto) {
        return vp2Result(409, "ALREADY_EXISTS", "Identificador de mensaje en uso");
    }
    return vp2Result(200, "OK", "Mensaje ya guardado", existente);
}
const ahora = Date.now();
const [recientes] = await connection.sql(
    "SELECT COUNT(*) AS total FROM mensajes WHERE autorId = ? AND fechaHora > ?",
    auth.uid, new Date(ahora - 60_000).toISOString(),
);
if (recientes.total >= CHAT_MAXIMO_POR_MINUTO) {
    return vp2Result(429, "RATE_LIMITED", "Espera antes de enviar otro mensaje");
}
// En la transacción de escritura, incrementar dentro del lobby evita perder mensajes
// insertados después del cursor con la misma hora o tras un ajuste del reloj.
const [ultimo] = await connection.sql(
    "SELECT fechaHora FROM mensajes WHERE lobbyId = ? ORDER BY fechaHora DESC, id DESC LIMIT 1",
    datos.lobbyId,
);
const fechaHora = new Date(ultimo ? Math.max(ahora, Date.parse(ultimo.fechaHora) + 1) : ahora).toISOString();
await connection.sql("INSERT INTO mensajes(id, lobbyId, autorId, texto, fechaHora) VALUES(?, ?, ?, ?, ?)",
    datos.mensajeId, datos.lobbyId, auth.uid, texto, fechaHora);
const [guardado] = await connection.sql(`${chatSelect} WHERE m.id = ?`, datos.mensajeId);
if (!guardado) throw new Error("Mensaje no recuperado");
return vp2Result(201, "CREATED", "Mensaje guardado", guardado);
