-- Destructive; approved isolated test database only.
BEGIN;
DELETE FROM participaciones;
DELETE FROM lobbies;
DELETE FROM usuarios;
COMMIT;
-- Confirm agreed categories remain, then run PRAGMA integrity_check and foreign_key_check.
