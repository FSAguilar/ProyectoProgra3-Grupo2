-- Apply only to an isolated test database after confirming a restorable backup.
ALTER TABLE usuarios ADD COLUMN rol TEXT NOT NULL DEFAULT 'USUARIO'
    CHECK (rol IN ('USUARIO', 'REVISOR', 'ADMINISTRADOR'));

-- Verify with PRAGMA table_info(usuarios), PRAGMA integrity_check and PRAGMA foreign_key_check.
