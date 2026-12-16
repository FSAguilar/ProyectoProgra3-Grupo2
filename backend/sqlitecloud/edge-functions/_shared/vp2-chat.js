const CHAT_MINIMO_BASE = 6;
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
        `SELECT l.titulo, l.organizadorId, l.estado, l.cupoMaximo,
                (SELECT COUNT(*) FROM participaciones p
                 WHERE p.lobbyId = l.id AND p.estado = 'CONFIRMADA') AS confirmados,
                (SELECT estado FROM participaciones p
                 WHERE p.lobbyId = l.id AND p.usuarioId = ?) AS participacion
         FROM lobbies l WHERE l.id = ?`,
        uid, lobbyId,
    );
    if (!lobby) return { error: vp2Result(404, "LOBBY_NOT_FOUND", "Lobby inexistente") };
    if (lobby.organizadorId !== uid && lobby.participacion !== "CONFIRMADA") {
        return { error: vp2Result(403, "FORBIDDEN", "No tienes acceso a este chat") };
    }
    // El organizador no puede inscribirse. Una fila histórica confirmada sí ocupa una plaza.
    const minimoConfirmados = Math.min(CHAT_MINIMO_BASE, lobby.cupoMaximo);
    const habilitado = ["ACTIVO", "LLENO", "EN_PROCESO"].includes(lobby.estado);
    const acceso = lobby.estado === "FINALIZADO" ? "SOLO_LECTURA"
        : habilitado && lobby.confirmados >= minimoConfirmados ? "ACTIVO" : "BLOQUEADO";
    return { acceso, tituloLobby: lobby.titulo, confirmados: lobby.confirmados, minimoConfirmados,
        motivoBloqueo: acceso !== "BLOQUEADO" ? null : habilitado ? "MINIMO" : "ESTADO" };
}

function chatCursor(mensaje) {
    return mensaje ? { fechaHora: mensaje.fechaHora, id: mensaje.id } : null;
}
