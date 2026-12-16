-- Capturar este inventario antes y después de ejecutar 004_mensajes.sql.
-- Ambas ejecuciones deben mostrar las mismas definiciones preexistentes.
SELECT type, name, tbl_name, sql
FROM sqlite_schema
WHERE tbl_name IN ('usuarios', 'categorias', 'lobbies', 'participaciones')
ORDER BY type, name;

-- Ejecutar el resto después de la migración. foreign_keys debe ser 1.
PRAGMA foreign_keys;
SELECT name, sql FROM sqlite_schema WHERE name = 'mensajes';
PRAGMA table_info('mensajes');
PRAGMA foreign_key_list('mensajes');
PRAGMA index_list('mensajes');
PRAGMA index_info('index_mensajes_lobby_fecha_id');
PRAGMA index_info('index_mensajes_autor_fecha');
-- La comprobación de claves foráneas debe devolver cero filas.
PRAGMA foreign_key_check('mensajes');
