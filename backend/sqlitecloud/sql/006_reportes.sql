BEGIN IMMEDIATE;
CREATE TABLE IF NOT EXISTS reportes (
    id TEXT NOT NULL PRIMARY KEY,
    denuncianteId TEXT NOT NULL REFERENCES usuarios(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    tipo TEXT NOT NULL CHECK(tipo IN ('LOBBY','MENSAJE')),
    contenidoId TEXT NOT NULL,
    lobbyId TEXT NOT NULL,
    referencia TEXT NOT NULL,
    evidencia TEXT,
    motivo TEXT NOT NULL CHECK(motivo IN ('ACTIVIDAD_PELIGROSA','ACOSO','CONTENIDO_INAPROPIADO','OTRO')),
    detalle TEXT CHECK(detalle IS NULL OR length(detalle) BETWEEN 1 AND 500),
    creadoEn TEXT NOT NULL,
    estado TEXT NOT NULL DEFAULT 'PENDIENTE' CHECK(estado IN ('PENDIENTE','RESUELTO','DESCARTADO')),
    resueltoPor TEXT REFERENCES usuarios(id) ON UPDATE CASCADE ON DELETE RESTRICT,
    resueltoEn TEXT,
    motivoResolucion TEXT,
    CHECK ((estado = 'PENDIENTE' AND resueltoPor IS NULL AND resueltoEn IS NULL AND motivoResolucion IS NULL)
        OR (estado <> 'PENDIENTE' AND resueltoPor IS NOT NULL AND resueltoEn IS NOT NULL
            AND motivoResolucion IS NOT NULL AND length(trim(motivoResolucion)) BETWEEN 1 AND 500)),
    UNIQUE (denuncianteId, tipo, contenidoId)
);
CREATE INDEX IF NOT EXISTS index_reportes_lobby ON reportes(lobbyId);
CREATE INDEX IF NOT EXISTS index_reportes_creado ON reportes(creadoEn DESC, id DESC);
CREATE INDEX IF NOT EXISTS index_reportes_denunciante_fecha ON reportes(denuncianteId, creadoEn);
COMMIT;
