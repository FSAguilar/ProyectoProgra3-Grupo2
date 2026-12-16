# Despliegue manual de CHAT-01

CHAT-01 prepara los artefactos y pruebas locales. La migración, la configuración del gateway, el despliegue y las pruebas entre dispositivos se realizan manualmente.

## Actualización MEJ-04 y MEJ-08

CHAT-01 conserva su migración original. Para actualizar un entorno con CHAT-01, aplica `005_ciclo_lobby.sql` como parte del [despliegue de las mejoras](MEJORAS_DEPLOYMENT.md) y actualiza **ambas** funciones del chat con sus bundles de `dist`. El umbral 1 no introduce una migración por sí mismo. Usa los casos 29–32 del [inventario manual](../backend/sqlitecloud/tests/manual/mejoras/README.md) para comprobar bloqueo, historial, reactivación y solo lectura. Las operaciones mantienen los cursores y el contrato de idempotencia. `organizadorId` es aditivo.

## A · Preparación

1. Abre el [Dashboard de SQLite Cloud](https://dashboard.sqlitecloud.io) y elige el proyecto correspondiente a la URL existente de VamosPues. En el inventario del proyecto, la base es `vamospues_dbbuc.db`. Comprueba que sea la base del entorno elegido.
2. Haz un respaldo recuperable y prueba primero en una copia aislada. Conserva la versión desplegada de las funciones existentes y sus permisos.
3. Identifica `backend/sqlitecloud/sql/004_mensajes.sql` y `backend/sqlitecloud/sql/verificar_mensajes.sql`. Los artefactos de funciones están en `backend/sqlitecloud/dist/`. Con Node 24 puedes regenerarlos con `node backend/sqlitecloud/scripts/build-functions.js` y comparar con `node backend/sqlitecloud/scripts/build-functions.js --check`.
4. Comprueba que `usuarios.rol` ya exista. `sql/001_roles.sql` corresponde al despliegue previo y requiere revisión si falta esa columna.

## B · Migración SQL

1. Abre la consola SQL de la base seleccionada. En una sesión con permiso de esquema, habilita la integridad referencial con `PRAGMA foreign_keys = ON;` y comprueba que `PRAGMA foreign_keys;` devuelva `1`.
2. Abre `backend/sqlitecloud/sql/verificar_mensajes.sql` y ejecuta el primer SELECT. Guarda el inventario de definiciones para compararlo tras la migración.
3. Abre `backend/sqlitecloud/sql/004_mensajes.sql`. Ejecuta el bloque completo sobre esa misma base. Debe confirmar la transacción y crear `mensajes` y dos índices.
4. Ejecuta todas las consultas de `verificar_mensajes.sql`. El inventario de las cuatro tablas previas debe coincidir. Comprueba cinco columnas en `mensajes`, dos claves foráneas y los índices `index_mensajes_lobby_fecha_id` e `index_mensajes_autor_fecha`. La comprobación de integridad debe devolver cero filas.
5. Verifica también `foreign_keys` en la conexión de ejecución de las funciones. Un conflicto de esquema en una tabla preexistente con el mismo nombre requiere revisión antes de desplegar. La migración es aditiva y repetible con el esquema esperado.

## C · Edge Functions y gateway

1. En el mismo proyecto abre **Edge Functions** y crea una **Javascript Function** por cada fila. Copia el contenido completo del JavaScript final al editor y elige la base correspondiente. El procedimiento de creación y la ubicación de la URL en **Details** están descritos en la [documentación oficial de SQLite Cloud](https://docs.sqlitecloud.io/docs/aisearch-documents).
2. Configura cada ruta con el mismo mecanismo POST de las funciones vp2 actuales, con identidad de ejecución de mínimo privilegio. La documentación del proyecto enumera los requisitos de runtime y despliegue. [Inventario de despliegue vp2](../backend/sqlitecloud/DEPLOY.md).
3. Para lectura concede SELECT sobre `usuarios`, `lobbies`, `participaciones` y `mensajes`. Para envío concede los mismos SELECT y el INSERT en `mensajes`. Conserva el permiso para transacciones de la identidad vp2. Verifica que `BEGIN`, las consultas y el cierre pertenezcan a la misma conexión y que la respuesta HTTP refleje el estado de la función. Confirma Web Crypto, parámetros enlazados y acceso de salida al servicio de claves públicas Firebase. Los roles de SQLite Cloud pueden acotarse por base y tabla. [Gestión de usuarios y roles](https://docs.sqlitecloud.io/docs/users).
4. Verifica que no haya rutas SQL directas ni permisos administrativos de cliente. Ambas funciones requieren correo verificado e ID Token válido dentro del cuerpo. El cliente Android vp2 actual no envía `Authorization`. Si el entorno de pruebas exige credencial adicional del gateway para tráfico interno, usa la configuración aprobada del equipo y verifica también el acceso con el contrato Android real. Para REST con API key, SQLite Cloud documenta `Authorization: Bearer <API_KEY>`, con los permisos del usuario de SQLite asociado. La compatibilidad de las Edge Functions con el contrato Android debe probarse en el entorno elegido. [API keys de SQLite Cloud](https://docs.sqlitecloud.io/docs/apikey).
5. Despliega primero en la copia de pruebas. Abre **Details** y verifica la URL y el método expuestos, manteniendo el proyecto/base correctos.

| Nombre exacto | Archivo final | Método | Datos |
| --- | --- | --- | --- |
| `vp2-get-mensajes` | `backend/sqlitecloud/dist/vp2-get-mensajes.js` | POST | `lobbyId`, `limit` opcional y como máximo uno de `antes` o `despues` |
| `vp2-enviar-mensaje` | `backend/sqlitecloud/dist/vp2-enviar-mensaje.js` | POST | `lobbyId`, `mensajeId` UUID y `texto` |

Ambos reciben `Content-Type: application/json` y `{ "firebaseToken": "ID_TOKEN", "datos": { ... } }`. Los parámetros viajan en `datos`. El token Firebase identifica a la persona. La credencial opcional del gateway identifica al cliente de pruebas de infraestructura.

## D · Pruebas manuales de API

1. Usa cuentas ficticias de pruebas verificadas y registradas mediante el flujo autorizado de la app. Para obtener un ID Token desde un cliente autorizado en un equipo de desarrollo, inicia sesión en Firebase Authentication con esa cuenta y recupera el token vigente mediante el SDK de Firebase, equivalente a la llamada que realiza `FirebaseAuthRepository`. Mantén el resultado en memoria en el cliente de pruebas, úsalo en la petición y evita registrarlo, guardarlo en archivos, exportar ambientes o capturarlo en pantallas. Nunca compartas el token ni lo pegues en el repositorio.
2. Abre [la matriz de pruebas manuales](../backend/sqlitecloud/tests/manual/chat/README.md). Copia el JSON correspondiente como cuerpo, reemplaza los marcadores en la sesión de pruebas y usa la cuenta y el estado de participación de la fila.
3. Comprueba el código HTTP, el código de negocio y los efectos en SQLite. Ejecuta las pruebas de revocación y frecuencia en un lobby de la copia de pruebas. Usa UUID nuevos para operaciones distintas y conserva el UUID original para un reintento.

## E · Swagger

1. Abre `docs/api/openapi.yaml` en una instancia local y autorizada de Swagger Editor o Swagger UI. Selecciona la URL HTTPS del gateway de pruebas.
2. En la etiqueta **Chat**, abre la operación y usa el ejemplo o el JSON correspondiente. Completa el ID Token solo en la instancia local. Si el gateway restringe CORS, prepara la solicitud con Swagger y ejecútala con un cliente HTTPS local autorizado.
3. Usa `cursorAnterior` para recuperar historial y `cursorNuevo` para recuperar mensajes recientes. Copia juntos el ID y la fecha del cursor.

## F · Android

1. Comprueba el origen de pruebas configurado en el `RetrofitClient` existente. Usa `MODO_DEMO=false` para verificar el chat remoto. Conserva Firebase Authentication y la configuración de firma de v0.2.5. Ejecuta desde el proyecto `./gradlew.bat :app:testDebugUnitTest`, `./gradlew.bat :app:assembleDebug` y, si procede, `./gradlew.bat :app:lintDebug`.
2. Inicia sesión con el organizador y un participante confirmado en dos dispositivos o emuladores. Ambos deben superar el mínimo del lobby. Desde **Chat** selecciona el lobby, o navega por **Mis lobbies**, abre el detalle y pulsa **Abrir chat**.
3. Envía desde cada cuenta y comprueba que la otra recibe la actualización mientras la pantalla está visible. Revisa autor, estilo de burbuja, separación de días, carga de historial y retorno desde segundo plano. Prueba un corte de red y su recuperación.
4. Repite con una cuenta ajena, una pendiente y una que pierde autorización con el chat abierto. Prueba un lobby finalizado con ambas cuentas autorizadas y comprueba que se consulta el historial en solo lectura.
5. Con firma local configurada, ejecuta `./gradlew.bat :app:assembleRelease` de acuerdo con [la guía de firma](RELEASE_SIGNING.md). Instala el APK firmado en un dispositivo de pruebas y repite el flujo remoto, incluida la deserialización. Mantén la configuración R8 de v0.2.5.

## G · Diagnóstico

| Resultado | Comprobación |
| --- | --- |
| 401 UNAUTHENTICATED | Verifica vigencia, proyecto Firebase y presencia del ID Token en el body. Un 401 sin envelope puede provenir del gateway. |
| 403 con cuenta válida | Revisa correo verificado, estado de cuenta, membresía, mínimo y estado del lobby. Valida que las reglas del gateway coincidan con las de vp2. |
| 404 | Si devuelve LOBBY_NOT_FOUND, verifica el ID y la base. Si responde el gateway, revisa el nombre, la ruta y el despliegue de la función. |
| 503 | Comprueba la tabla e índices, salida a claves de Firebase, permisos SQL y afinidad de la conexión durante la transacción. |
| Chat bloqueado | Comprueba el estado y que exista un confirmado distinto del organizador. Con cero, el organizador solo puede consultar historial previo cuando existe. |
| Mensajes sin actualizar | Confirma que el destino esté visible, que la red esté validada y que el cursor pertenezca al lobby. Revisa los errores sin incluir el token en logs. |
| Error Gradle o release | Comprueba JDK, SDK, Gradle, firma local y diagnóstico de R8. Contrasta con [el plan de release](RELEASE_TEST_PLAN.md) antes de cambiar la configuración. |
