# C5.0 · Inventario de despliegue de SQLite Cloud

Los artefactos de `dist/` son las unidades de despliegue. Cada uno contiene el verificador único de `edge-functions/_shared/firebase-auth.js`, el soporte de transacciones y su operación. Ninguna función llama a otra. Las funciones históricas de `legacy/` se conservan como referencia y los artefactos nuevos se generan sin modificarlas.

## Actualización MEJ-01 a MEJ-08

La [guía de mejoras](../../docs/MEJORAS_DEPLOYMENT.md) identifica las seis funciones nuevas, las ocho modificadas, las migraciones y las verificaciones. El inventario que sigue describe la base C5.0.

## Preparación local

Desde la raíz, con Node 24 o compatible con `node:sqlite`:

```powershell
node backend/sqlitecloud/scripts/build-functions.js
node backend/sqlitecloud/scripts/build-functions.js --check
node --test backend/sqlitecloud/tests/*.test.js
```

## Dependencias y permisos

Todas las filas requieren el esquema archivado, la columna `usuarios.rol` de `sql/001_roles.sql`, una identidad de ejecución sin acceso administrativo y salida HTTPS solo al servicio de claves públicas de Firebase indicado en el verificador. El runtime debe suministrar Web Crypto, `fetch`, `request.data`, `request.method` con valor `POST` y una conexión con parámetros enlazados, `RETURNING` y transacciones fijadas a la misma sesión. Verificar en staging que el gateway aplica el estado HTTP del envelope y que `BEGIN`, las consultas y el cierre de la transacción comparten la misma conexión.

Los permisos de la tabla distinguen rol de la cuenta y operaciones SQL de la identidad de ejecución. Las lecturas protegidas requieren consultar el perfil del actor en `usuarios`, además de las tablas indicadas. Las escrituras requieren `BEGIN IMMEDIATE`, `COMMIT` y `ROLLBACK` en la identidad de mínimo privilegio. Los campos de actor y query enviados por el cliente se ignoran. El actor siempre es `sub` del token verificado. El rol y estado salen de SQLite. Las cuentas suspendidas o baneadas pueden leer su perfil propio. La creación repetida puede devolver el perfil propio existente y conserva sus datos, rol y estado.

## Orden recomendado

Preparar esquema y revisar permisos de ejecución antes de crear las funciones. Aplicar el orden por grupos a una copia aislada. Las pruebas de cada grupo requieren los datos o estados que describe la tabla.

| Orden | Edge Function | Archivo | Cuenta y alcance | Dependencias y permisos SQL |
| --- | --- | --- | --- | --- |
| 1 | `vp2-me` | `dist/vp2-me.js` | Correo verificado, perfil propio incluso restringido | SELECT usuarios |
| 1 | `vp2-crear-mi-perfil` | `dist/vp2-crear-mi-perfil.js` | Correo verificado, UID propio | SELECT e INSERT usuarios |
| 1 | `vp2-actualizar-mi-perfil` | `dist/vp2-actualizar-mi-perfil.js` | Activa, perfil propio | SELECT y UPDATE usuarios |
| 2 | `vp2-get-categorias` | `dist/vp2-get-categorias.js` | Activa | SELECT categorías |
| 2 | `vp2-get-categoria` | `dist/vp2-get-categoria.js` | Activa | SELECT categorías |
| 2 | `vp2-crear-categoria` | `dist/vp2-crear-categoria.js` | Administrador activo | INSERT categorías |
| 2 | `vp2-actualizar-categoria` | `dist/vp2-actualizar-categoria.js` | Administrador activo | UPDATE categorías |
| 2 | `vp2-eliminar-categoria` | `dist/vp2-eliminar-categoria.js` | Administrador activo, sin dependencias | SELECT categorías y lobbies, DELETE categorías |
| 3 | `vp2-get-lobbies-publicos-activos` | `dist/vp2-get-lobbies-publicos-activos.js` | Activa, solo públicos activos | SELECT lobbies, categorías, usuarios y participaciones |
| 3 | `vp2-get-lobbies-categoria` | `dist/vp2-get-lobbies-categoria.js` | Activa, solo públicos activos por categoría | SELECT categorías, lobbies y participaciones |
| 3 | `vp2-get-lobbies-detalle` | `dist/vp2-get-lobbies-detalle.js` | Administrador activo | SELECT lobbies, categorías y usuarios |
| 3 | `vp2-get-lobby` | `dist/vp2-get-lobby.js` | Activa, visibilidad según propiedad, estado y participación | SELECT lobbies, categorías, usuarios y participaciones |
| 3 | `vp2-get-mis-lobbies` | `dist/vp2-get-mis-lobbies.js` | Activa, propios y relacionados | SELECT lobbies, usuarios, categorías y participaciones |
| 3 | `vp2-crear-lobby` | `dist/vp2-crear-lobby.js` | Activa, organizador propio | SELECT usuarios y categorías, INSERT lobbies |
| 3 | `vp2-actualizar-lobby` | `dist/vp2-actualizar-lobby.js` | Activa, organizador propietario | SELECT lobbies, categorías y participaciones, UPDATE lobbies |
| 3 | `vp2-eliminar-lobby` | `dist/vp2-eliminar-lobby.js` | Activa, organizador propietario, sin participaciones | SELECT lobbies y participaciones, DELETE lobbies |
| 4 | `vp2-get-lobbies-pendientes` | `dist/vp2-get-lobbies-pendientes.js` | Revisor o administrador activo | SELECT lobbies, categorías y usuarios |
| 4 | `vp2-revisar-lobby` | `dist/vp2-revisar-lobby.js` | Revisor o administrador activo, lobby pendiente | SELECT y UPDATE lobbies |
| 5 | `vp2-get-participaciones` | `dist/vp2-get-participaciones.js` | Activa, organizador ve todas y el resto su propia fila | SELECT lobbies, participaciones y usuarios |
| 5 | `vp2-crear-participacion` | `dist/vp2-crear-participacion.js` | Activa, cupo y acceso válidos, invitación para privados | SELECT lobbies, participaciones y categorías, INSERT/UPDATE participaciones, UPDATE lobbies |
| 5 | `vp2-actualizar-participacion` | `dist/vp2-actualizar-participacion.js` | Activa, cancelar participación propia activa | SELECT/UPDATE participaciones y lobbies |
| 5 | `vp2-eliminar-participacion` | `dist/vp2-eliminar-participacion.js` | Activa, purgar participación propia cancelada | SELECT/DELETE participaciones |
| 5 | `vp2-resolver-solicitud` | `dist/vp2-resolver-solicitud.js` | Activa, organizador propietario, participante objetivo pendiente | SELECT lobbies, usuarios, participaciones y categorías, UPDATE participaciones y lobbies |

Los permisos SQL incluyen la lectura de columnas usadas por `RETURNING` y las comprobaciones de claves foráneas. Confirmar el alcance efectivo del proveedor en staging. No conceder SQL directo al cliente ni permisos DDL al ejecutor. Las operaciones administrativas de `sql/002_admin_roles.sql` requieren un operador autorizado separado y bindings de UID y rol.

## Incompatibilidades con Android para C5

| Hallazgo en Retrofit o su integración | Consecuencia |
| --- | --- |
| `RemoteLobbyRepository.aIdentidad()` construye otro objeto para el mismo UID. `FirebaseAuthRepository.obtenerIdToken` compara la instancia de sesión por referencia. | Las operaciones autenticadas de negocio pueden fallar antes de llegar al backend. C5 debe pasar la identidad emitida por la sesión y preservar la protección contra reingresos del mismo UID. |
| `cancelarParticipacionAutenticado` y `eliminarParticipacionAutenticado` usan `vp2-eliminar-participacion`. | El backend distingue cancelación y purga. La primera debe llamar `vp2-actualizar-participacion` y la segunda conserva su ruta. |
| El alta Android no envía correo de verificación ni actualiza el token después de verificar. | Una cuenta recién registrada recibe `403 EMAIL_NOT_VERIFIED` incluso en `vp2-me`. C5 necesita un flujo explícito de verificación y refresco del token antes de aprovisionar. El permiso no se relaja en el servidor. |
| Partes de los servicios de categorías y listados administrativos siguen declarando rutas legacy. | Migrar o retirar llamadas antes del corte. Existen equivalentes vp2 para las lecturas por categoría y administrativas y para escrituras de categorías. `get-lobbies` genérico y el CRUD de usuarios de prueba quedan fuera del cliente autenticado. |
| El formulario Android acepta un nombre no vacío. El backend exige entre 2 y 80 caracteres después de recortar espacios. | C5 debe alinear la validación local para evitar un `400 INVALID_DATA` al completar el perfil. |
| `CrearLobbyDto` aún incluye `organizadorId` y el DTO de edición omite fecha y ubicación. | El servidor ignora `organizadorId` y conserva fecha y ubicación al recibir una edición parcial del propietario. Retirar el campo de actor obsoleto en C5. |

La autorrevisión conserva la regla histórica y sigue pendiente de decisión del equipo según C0. Si el equipo decide prohibirla, se requiere comprobar propiedad también en la decisión de moderación y agregar pruebas antes del corte.

## Validación operativa pendiente

1. Respaldar y verificar que se pueda restaurar la base. Crear una copia aislada con datos ficticios. Comprobar esquema, nombres, índices y FKs. Aplicar `001_roles.sql` una sola vez si falta la columna. El script `003_test_reset.sql` requiere autorización separada y una base de prueba aislada.
2. Configurar y probar las funciones privadas con la identidad de ejecución de menor privilegio. Verificar referencia a la copia, metadato POST, estado HTTP, persistencia de conexión, concurrencia de cupos y revisión, ausencia de SQL directo y comportamiento al revocar un rol.
3. Confirmar TLS, límites de tamaño y frecuencia en el gateway, salida solo a claves públicas y ausencia de tokens en logs y traces. Confirmar manejo de rotación y indisponibilidad de claves. El verificador aplica la vigencia de caché indicada por el servicio y vuelve a consultar al vencer.
4. Definir el tratamiento de revocación y cuentas Firebase deshabilitadas. La firma local y el estado de SQLite no comprueban revocación inmediata de Firebase. Resolver el requisito y aprobar la política antes de producción.
5. Ejecutar la matriz de staging con cuentas ficticias verificadas y sin verificar, incluyendo token inválido, caducado, firma incorrecta, perfil inexistente, repetición del alta, permisos de propiedad y transiciones concurrentes. Cerrar las rutas legacy y cualquier credencial compartida que permita acceso alternativo antes del corte autorizado.

Las pruebas de este cambio ejecutan los artefactos con claves sintéticas y SQLite en memoria. No demuestran seguridad real del gateway, aislamiento ni permisos de producción.
