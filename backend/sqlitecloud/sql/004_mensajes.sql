-- Ejecutar con claves foráneas habilitadas. Verificar con PRAGMA foreign_keys.
BEGIN IMMEDIATE;

CREATE TABLE IF NOT EXISTS mensajes (
    id TEXT NOT NULL PRIMARY KEY,
    lobbyId TEXT NOT NULL,
    autorId TEXT NOT NULL,
    texto TEXT NOT NULL CHECK (
        length(texto) BETWEEN 1 AND 2000
        AND instr(texto, char(0)) = 0
        AND length(trim(texto, char(9, 10, 11, 12, 13, 32))) > 0
    ),
    fechaHora TEXT NOT NULL CHECK (
        length(fechaHora) = 24
        AND fechaHora = coalesce(strftime('%Y-%m-%dT%H:%M:%fZ', fechaHora), '')
    ),
    FOREIGN KEY (lobbyId) REFERENCES lobbies(id) ON UPDATE CASCADE ON DELETE CASCADE,
    FOREIGN KEY (autorId) REFERENCES usuarios(id) ON UPDATE CASCADE ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS index_mensajes_lobby_fecha_id ON mensajes(lobbyId, fechaHora, id);
CREATE INDEX IF NOT EXISTS index_mensajes_autor_fecha ON mensajes(autorId, fechaHora);

COMMIT;
