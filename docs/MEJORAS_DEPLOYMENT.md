# Despliegue manual de MEJ-01 a MEJ-08

## 1. Preparación y respaldo

Identifica la base que usan actualmente las funciones VP2 del entorno. En una sesión autorizada del proveedor, consulta `LIST BACKUP SETTINGS` y `LIST BACKUPS DATABASE NOMBRE_BASE`. Registra fecha UTC, generación e índice del punto anterior al cambio. Si el respaldo continuo no está activo, configura un respaldo siguiendo la política del proyecto y espera a que exista un punto utilizable. Valida un ensayo de restauración en una base o entorno aislado. Restaurar sobre la base de origen la deja temporalmente indisponible. [Comandos de respaldo de SQLite Cloud](https://docs.sqlitecloud.io/docs/backup-commands)

Prepara una copia de pruebas con usuarios sintéticos. Usa `node backend/sqlitecloud/scripts/build-functions.js --check` con Node compatible con `node:sqlite` para verificar los artefactos locales. Conserva una copia de los bundles actualmente desplegados. Confirma que las rutas legacy no estén disponibles para clientes que podrían evitar las reglas VP2.

## 2. Migraciones

Antes de avanzar, comprueba que existen `usuarios.rol`, `lobbies`, `participaciones` y la tabla `mensajes` de CHAT-01. Activa o verifica la aplicación de claves foráneas con `PRAGMA foreign_keys` en la conexión que ejecutará consultas y escrituras.

1. Aplica [005_ciclo_lobby.sql](../backend/sqlitecloud/sql/005_ciclo_lobby.sql). Verifica con `PRAGMA table_info(lobbies)` que existen `canceladoEn` y `motivoRechazo`. Los registros anteriores conservan sus valores y las columnas nuevas empiezan en NULL.
2. Aplica [006_reportes.sql](../backend/sqlitecloud/sql/006_reportes.sql). Verifica que existe la tabla con sus restricciones y los tres índices explícitos. La tabla debe quedar vacía si se crea por primera vez.
3. Ejecuta [verificar_mejoras.sql](../backend/sqlitecloud/sql/verificar_mejoras.sql). Se esperan cero filas de `foreign_key_check` y cero cancelaciones inconsistentes. Inspecciona la distribución de estados de los reportes cuando la base ya tenga datos.

En un cliente que conserva la conexión, ejecuta cada archivo como una unidad. Si SQLite Cloud Studio abre sesiones independientes por envío, ejecuta cada `ALTER TABLE` por separado y verifica la columna antes de continuar. Para 006, ejecuta primero el `CREATE TABLE` y después cada `CREATE INDEX`. Omite `BEGIN IMMEDIATE` y `COMMIT` al usar llamadas independientes. Si se interrumpe la ejecución, comprueba qué columnas ya existen y aplica solamente las faltantes. Espera a completar las verificaciones antes de desplegar funciones.

## 3. Funciones y permisos

Crea las seis funciones nuevas y actualiza las ocho existentes de la tabla con sus JavaScript completos. Configura todas contra la base verificada. Las otras funciones pueden conservar la versión desplegada. Cada proceso necesita además SELECT sobre el perfil del actor en `usuarios` para comprobar cuenta y rol. Cada lectura usa una transacción de lectura. Cada escritura usa `BEGIN IMMEDIATE` y necesita ejecutar COMMIT y ROLLBACK en esa misma sesión. Los nombres exactos en el esquema son `categorias`, `lobbies`, `participaciones`, `usuarios`, `mensajes` y `reportes`.

| Edge Function | Acción | Archivo en backend/sqlitecloud/dist/ | Rol de aplicación | Migración | Permisos SQL adicionales | Casos JSON |
| --- | --- | --- | --- | --- | --- | --- |
| `vp2-cancelar-lobby` | Nueva | [vp2-cancelar-lobby.js](../backend/sqlitecloud/dist/vp2-cancelar-lobby.js) | Organizador | 005 | SELECT y UPDATE lobbies | 06–07 |
| `vp2-get-perfil-publico` | Nueva | [vp2-get-perfil-publico.js](../backend/sqlitecloud/dist/vp2-get-perfil-publico.js) | Organizador | — | SELECT usuarios, lobbies, participaciones | 08–12 |
| `vp2-crear-reporte` | Nueva | [vp2-crear-reporte.js](../backend/sqlitecloud/dist/vp2-crear-reporte.js) | Cuenta con acceso al contenido | 005, 006 | SELECT reportes, lobbies, participaciones, mensajes. INSERT reportes | 18–23 |
| `vp2-get-reportes` | Nueva | [vp2-get-reportes.js](../backend/sqlitecloud/dist/vp2-get-reportes.js) | Administrador | 006 | SELECT reportes | 24 |
| `vp2-get-reporte` | Nueva | [vp2-get-reporte.js](../backend/sqlitecloud/dist/vp2-get-reporte.js) | Administrador | 006 | SELECT reportes | 25 |
| `vp2-resolver-reporte` | Nueva | [vp2-resolver-reporte.js](../backend/sqlitecloud/dist/vp2-resolver-reporte.js) | Administrador | 006 | SELECT y UPDATE reportes | 26–28 |
| `vp2-eliminar-lobby` | Modificada | [vp2-eliminar-lobby.js](../backend/sqlitecloud/dist/vp2-eliminar-lobby.js) | Organizador | 006 | SELECT lobbies, participaciones, mensajes, reportes. DELETE lobbies | 01–05 |
| `vp2-actualizar-lobby` | Modificada | [vp2-actualizar-lobby.js](../backend/sqlitecloud/dist/vp2-actualizar-lobby.js) | Organizador | 005 | SELECT lobbies, categorías y participaciones. UPDATE lobbies | 36 |
| `vp2-get-lobby` | Modificada | [vp2-get-lobby.js](../backend/sqlitecloud/dist/vp2-get-lobby.js) | Cuenta con acceso al lobby | 005, 006 | SELECT lobbies, usuarios, categorías, participaciones, mensajes, reportes | 33 |
| `vp2-get-mis-lobbies` | Modificada | [vp2-get-mis-lobbies.js](../backend/sqlitecloud/dist/vp2-get-mis-lobbies.js) | Cuenta activa | 005 | SELECT lobbies, usuarios, categorías, participaciones | 35 |
| `vp2-get-participaciones` | Modificada | [vp2-get-participaciones.js](../backend/sqlitecloud/dist/vp2-get-participaciones.js) | Organizador o propia fila | — | SELECT lobbies, usuarios, participaciones | 34 |
| `vp2-revisar-lobby` | Modificada | [vp2-revisar-lobby.js](../backend/sqlitecloud/dist/vp2-revisar-lobby.js) | Revisor o administrador | 005 | SELECT lobbies y participaciones. UPDATE lobbies | 13–17 |
| `vp2-get-mensajes` | Modificada | [vp2-get-mensajes.js](../backend/sqlitecloud/dist/vp2-get-mensajes.js) | Organizador o confirmado | 005 | SELECT lobbies, usuarios, participaciones, mensajes | 29, 37–38 |
| `vp2-enviar-mensaje` | Modificada | [vp2-enviar-mensaje.js](../backend/sqlitecloud/dist/vp2-enviar-mensaje.js) | Organizador o confirmado | 005 | SELECT lobbies, usuarios, participaciones, mensajes. INSERT mensajes | 30–32 |

Otorga permisos SQL a la identidad de ejecución de cada función. El cliente Android accede por el gateway mediante POST y `Content-Type: application/json`, con cuerpo `{ "firebaseToken": "ID_TOKEN", "datos": {} }`. Mantén el gateway y el acceso HTTPS a las claves públicas de Firebase configurados como para CHAT-01. Revisa en staging Web Crypto, `fetch`, bindings SQL, `RETURNING`, propagación de estados HTTP y fijación de conexión. No concedas acceso directo a tablas ni privilegios administrativos a Android. [Inventario base](../backend/sqlitecloud/DEPLOY.md) · [OpenAPI](api/openapi.yaml)

Despliega primero las lecturas y los cambios compatibles. Actualiza `vp2-get-mensajes` y `vp2-enviar-mensaje` juntos para que compartan la nueva regla. Activa el rechazo con motivo después de que la herramienta de los revisores pueda enviarlo. v0.2.5 anterior identifica una cancelación como `BLOQUEADO`, ignora los campos adicionales y no distingue el motivo `CANCELADO` en el banner del chat. Una solicitud antigua de rechazo sin motivo válido recibe HTTP 400 con `INVALID_DATA`. Aprobación, cursores, idempotencia y formato de envelope conservan su forma.

Si MEJ-01 a MEJ-08 ya están desplegadas, esta corrección requiere actualizar solo `vp2-revisar-lobby` y `vp2-actualizar-lobby`, en ese orden. Concede a la función de revisión SELECT sobre `participaciones` para que pueda calcular el cupo al aprobar. Esta corrección usa el esquema existente.

## 4. Comprobación manual

1. Ejecuta la [matriz JSON](../backend/sqlitecloud/tests/manual/mejoras/README.md) con las cuentas y condiciones indicadas. Sustituye solo los marcadores por datos de prueba. Comprueba el código HTTP, el código de negocio y el efecto de cada escritura.
2. Compila con `./gradlew.bat :app:testDebugUnitTest --rerun-tasks`, `./gradlew.bat :app:assembleDebug` y `./gradlew.bat :app:lintDebug`. Con firma local disponible, usa `./gradlew.bat :app:assembleRelease`. Confirma que el paquete apunta al entorno de pruebas antes de ejecutar operaciones.
3. Ingresa como organizador. Desde el detalle, edita un lobby, abre una solicitud, consulta el perfil y acepta o rechaza. Elimina un lobby sin dependencias y cancela otro con historial. Comprueba Mis lobbies, Explorar y el estado de la conversación.
4. Abre el chat con cero confirmados y luego con uno. Envía y comprueba la identidad del autor, su agrupación y «Organizador». Da de baja al único confirmado. El organizador debe conservar historial, el envío debe fallar y el exconfirmado debe perder acceso. Confirma a otra persona y verifica la reactivación. Finaliza y cancela lobbies separados para comprobar solo lectura.
5. Reporta un lobby y un mensaje, repite el envío para comprobar duplicados y abre el panel con las cuentas Usuario, Revisor y Administrador. Revisa que solo Administrador pueda leer la evidencia y registrar la resolución. Rechaza una publicación como revisor y verifica el motivo y la edición desde la cuenta organizadora.
6. Repite las pruebas visuales con Light y Dark, datos largos, teclado, carga, vacío y error. Comprueba archivo release, firma y arranque en un dispositivo de prueba.
7. Revisa los commits locales. Cuando el equipo decida publicar la rama, haz push y abre el Pull Request hacia `develop`.

## 5. Diagnóstico

| Resultado | Comprobar |
| --- | --- |
| `EMAIL_NOT_VERIFIED`, `USER_INACTIVE`, `FORBIDDEN` | Correo del token, cuenta de la fila usuarios, rol vigente y relación con el lobby. |
| 404 sin envelope | Nombre de función, entorno del gateway y ruta. Un 404 de negocio contiene un código de la operación. |
| `SERVICE_UNAVAILABLE` | Base referenciada, ambas migraciones, egress para Firebase, permisos y afinidad de conexión. Revisa logs del proveedor sin credenciales o mensajes en claro. |
| `INVALID_DATA` al rechazar | Motivo entre 1 y 500 caracteres tras recortar espacios y cliente actualizado de revisión. |
| `CHAT_BLOCKED` con historial | Comprueba que todavía haya un confirmado distinto del organizador. El historial del organizador sigue disponible en solo lectura. |
| `CHAT_READ_ONLY` | Verifica finalización o cancelación. Comprueba que las dos funciones del chat se actualizaron juntas. |
| `HAS_DEPENDENCIES` | Verifica filas de participaciones, mensajes o reportes. La acción aplicable es cancelar. |
| Lint o pruebas instrumentadas | El classpath de Android Test usa el BOM de Compose del proyecto. Si la caché de configuración impide el informe, repite `:app:lintDebug --no-configuration-cache`. |
| Firma o R8 | Ejecuta la tarea de firma del proyecto, verifica las propiedades locales sin publicarlas y conserva R8. |

La generación y las pruebas locales usan bases en memoria. Las migraciones, el respaldo, el despliegue y las pruebas reales de gateway requieren ejecución manual en el entorno correspondiente.
