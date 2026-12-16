-- Aplicar cada ALTER TABLE una sola vez. Las columnas nuevas admiten filas existentes.
BEGIN IMMEDIATE;
ALTER TABLE lobbies ADD COLUMN canceladoEn TEXT;
ALTER TABLE lobbies ADD COLUMN motivoRechazo TEXT CHECK (
    motivoRechazo IS NULL OR length(trim(motivoRechazo)) BETWEEN 1 AND 500
);
COMMIT;
