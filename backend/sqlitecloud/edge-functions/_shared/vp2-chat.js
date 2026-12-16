const CHAT_MINIMO_CONFIRMADOS = 1;
const CHAT_LIMITE_PREDETERMINADO = 50;
const CHAT_LIMITE_MAXIMO = 100;
const CHAT_MAXIMO_TEXTO = 2000;
const CHAT_MAXIMO_POR_MINUTO = 10;
const CHAT_UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/;

const chatSelect = `SELECT m.id, m.lobbyId, m.autorId, u.nombre AS nombreAutor, m.texto, m.fechaHora
    FROM mensajes m JOIN usuarios u ON u.id = m.autorId`;

function chatIdValido(id) {
    return typeof id === "string" && id.length > 0 && id.length <= 128 && id === id.trim();
}

function chatCursorValido(cursor) {
    if (!vp2Object(cursor) || typeof cursor.id !== "string" || !CHAT_UUID.test(cursor.id)) return false;
    const fecha = cursor.fechaHora;
    if (typeof fecha !== "string" || fecha.length !== 24) return false;
    const timestamp = new Date(fecha);
    return Number.isFinite(timestamp.getTime()) && timestamp.toISOString() === fecha;
}

async function chatAcceso(lobbyId, uid) {
    const [lobby] = await connection.sql(
        `SELECT l.titulo, l.organizadorId, l.estado, l.canceladoEn,
                (SELECT COUNT(*) FROM participaciones p
                 WHERE p.lobbyId = l.id AND p.estado = 'CONFIRMADA' AND p.usuarioId <> l.organizadorId) AS confirmados,
                (SELECT estado FROM participaciones p
                 WHERE p.lobbyId = l.id AND p.usuarioId = ?) AS participacion
         FROM lobbies l WHERE l.id = ?`,
        uid, lobbyId,
    );
    if (!lobby) return { error: vp2Result(404, "LOBBY_NOT_FOUND", "Lobby inexistente") };
    if (lobby.organizadorId !== uid && lobby.participacion !== "CONFIRMADA") {
        return { error: vp2Result(403, "FORBIDDEN", "No tienes acceso a este chat") };
    }
    const minimoConfirmados = CHAT_MINIMO_CONFIRMADOS;
    const habilitado = ["ACTIVO", "LLENO", "EN_PROCESO"].includes(lobby.estado);
    const espera = habilitado && lobby.confirmados < minimoConfirmados;
    const [historial] = espera ? await connection.sql(
        "SELECT 1 AS existe FROM mensajes WHERE lobbyId = ? LIMIT 1", lobbyId,
    ) : [];
    const motivoBloqueo = lobby.canceladoEn ? "CANCELADO" : espera ? "MINIMO" :
        !habilitado && lobby.estado !== "FINALIZADO" ? "ESTADO" : null;
    const acceso = lobby.canceladoEn || lobby.estado === "FINALIZADO" || historial ? "SOLO_LECTURA"
        : habilitado && !espera ? "ACTIVO" : "BLOQUEADO";
    return { acceso, tituloLobby: lobby.titulo, organizadorId: lobby.organizadorId,
        confirmados: lobby.confirmados, minimoConfirmados, motivoBloqueo };
}

function chatCursor(mensaje) {
    return mensaje ? { fechaHora: mensaje.fechaHora, id: mensaje.id } : null;
}
