PRAGMA table_info(lobbies);
PRAGMA table_info(reportes);
PRAGMA index_list(reportes);
PRAGMA foreign_key_check;
SELECT estado, count(*) AS total FROM reportes GROUP BY estado;
SELECT count(*) AS cancelaciones_inconsistentes FROM lobbies WHERE canceladoEn IS NOT NULL AND estado <> 'BLOQUEADO';
