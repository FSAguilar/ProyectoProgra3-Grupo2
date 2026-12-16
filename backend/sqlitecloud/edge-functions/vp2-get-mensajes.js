if (!chatIdValido(datos.lobbyId)) return vp2Result(400, "MISSING_PARAMS", "Lobby requerido");
const limit = datos.limit === undefined ? CHAT_LIMITE_PREDETERMINADO : datos.limit;
const anterior = Object.hasOwn(datos, "antes");
const nuevo = Object.hasOwn(datos, "despues");
if (!Number.isInteger(limit) || limit < 1 || limit > CHAT_LIMITE_MAXIMO || (anterior && nuevo) ||
    (anterior && !chatCursorValido(datos.antes)) || (nuevo && !chatCursorValido(datos.despues))) {
    return vp2Result(400, "INVALID_DATA", "Límite o cursor inválido");
}
const acceso = await chatAcceso(datos.lobbyId, auth.uid);
if (acceso.error) return acceso.error;
if (acceso.acceso === "BLOQUEADO") {
    return vp2Result(200, "OK", "Chat bloqueado", { ...acceso, mensajes: [],
        cursorAnterior: null, cursorNuevo: null, hayMas: false });
}

const cursor = anterior ? datos.antes : datos.despues;
const condiciones = nuevo ? "AND (m.fechaHora, m.id) > (?, ?)"
    : anterior ? "AND (m.fechaHora, m.id) < (?, ?)" : "";
const orden = nuevo ? "ASC" : "DESC";
const parametros = cursor ? [datos.lobbyId, cursor.fechaHora, cursor.id, limit + 1] : [datos.lobbyId, limit + 1];
const filas = await connection.sql(`${chatSelect} WHERE m.lobbyId = ? ${condiciones}
    ORDER BY m.fechaHora ${orden}, m.id ${orden} LIMIT ?`, ...parametros);
const mensajes = filas.slice(0, limit);
if (!nuevo) mensajes.reverse();
return vp2Result(200, "OK", "Mensajes recuperados", { ...acceso, mensajes,
    cursorAnterior: chatCursor(mensajes[0]), cursorNuevo: chatCursor(mensajes[mensajes.length - 1]),
    hayMas: filas.length > limit });
