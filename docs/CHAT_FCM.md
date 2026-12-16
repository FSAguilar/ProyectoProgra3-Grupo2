# CHAT-02 · Diseño futuro de avisos con Firebase Cloud Messaging

SQLite Cloud seguirá siendo la fuente de mensajes y acceso. El chat actual funciona con polling mientras el destino está visible. CHAT-01 incluye `ChatRepository.invalidar(lobbyId)`, que una integración futura podrá invocar tras resolver la sesión y el lobby.

## Viabilidad

| Capacidad | Evidencia y estado |
| --- | --- |
| JavaScript en el Dashboard | SQLite Cloud documenta el editor, el despliegue y la URL del gateway. [Guía oficial](https://docs.sqlitecloud.io/docs/aisearch-documents). |
| HTTPS saliente | El verificador vp2 existente utiliza `fetch` y Web Crypto para consultar las claves públicas de Firebase. Su funcionamiento depende del runtime y de la salida habilitada en el entorno. La guía pública citada no confirma egress a los servicios OAuth y FCM. |
| Secretos y credenciales de servidor en Edge Functions | No se confirmó una inyección secreta con control de acceso y rotación ni una identidad de carga de trabajo compatible con ADC. También queda sin confirmar un mecanismo gestionado de reintentos o cola en ese runtime. |
| API HTTP v1 de FCM | Requiere un entorno confiable, permiso de envío y un access token OAuth 2.0 de corta duración con el ámbito `https://www.googleapis.com/auth/firebase.messaging`. Una cuenta de servicio con ADC permite evitar claves descargadas en entornos compatibles. [Autorización oficial](https://firebase.google.com/docs/cloud-messaging/send/v1-api). |

El envío directo desde SQLite Cloud queda pendiente de verificar en staging. La opción de implementación inicial es un servicio autenticado en Cloud Functions para Firebase o Cloud Run con identidad de servidor y ADC. Debe validar la procedencia del evento o leer un registro durable limitado a envíos de chat, confirmar la membresía actual en SQLite Cloud y enviar con IAM de mínimo privilegio. Cloud Functions para Firebase requiere el plan Blaze para desplegar. La configuración debe incluir proyecto, API, cuenta de servicio, permisos IAM, alertas y revisión de cargos del servicio que ejecute los avisos. [Cloud Functions para Firebase](https://firebase.google.com/docs/functions).

## Tabla futura

`dispositivos_fcm` incluiría `id TEXT PRIMARY KEY NOT NULL`, `usuarioId TEXT NOT NULL` con FK a `usuarios(id)` y eliminación en cascada, `token TEXT NOT NULL UNIQUE`, y `fechaActualizacion TEXT NOT NULL` en UTC del servidor. Un usuario puede tener varios IDs de instalación. Añadir índice por `usuarioId`, longitud acotada y no vacía de token y una expiración operativa. El ID estable identifica la instalación, y el token se trata como dato sensible. El endpoint de transferencia entre cuentas debe requerir prueba de control de la instalación o retirar previamente el registro de la cuenta anterior. Una simple colisión de token no debe transferir propiedad.

Este esquema es de diseño. No forma parte de las migraciones ejecutables de CHAT-01.

## Contratos futuros

| Operación | Datos | Comportamiento |
| --- | --- | --- |
| `POST vp2-registrar-dispositivo` | `firebaseToken` y `datos: { dispositivoId, token }` | Valida usuario activo, deriva propietario y registra o renueva esa instalación de forma idempotente. Ante una colisión con otra cuenta aplica el flujo de transferencia verificado. |
| `POST vp2-eliminar-dispositivo` | `firebaseToken` y `datos: { dispositivoId }` | Quita solo una instalación de la cuenta autorizada. Repetir la eliminación conserva el éxito. |

Registra el token al iniciar sesión y actualízalo con los eventos del SDK de FCM. Al cerrar sesión intenta retirar el registro mientras la identidad aún está disponible. Si no hay red, invalida la recepción local de esa cuenta y deja que caducidad, comprobación de destinatarios y reintento seguro retiren el registro antiguo. Revocar acceso a un lobby excluye a sus usuarios inmediatamente en la próxima selección de destinatarios. En caso de `UNREGISTERED`, retira el token. Para `INVALID_ARGUMENT` verifica primero que la solicitud de FCM sea válida. Los fallos transitorios usan backoff y un límite de reintentos. [Errores de FCM](https://firebase.google.com/docs/cloud-messaging/error-codes). [Mantenimiento de tokens](https://firebase.google.com/docs/cloud-messaging/manage-tokens).

## Flujo y plan

1. La Edge Function autentica, autoriza y guarda el mensaje.
2. Un aviso post-confirmación o un registro duradero de avisos alimenta al servicio de envío. Un fallo de entrega deja intacto el mensaje guardado.
3. El servicio consulta destinatarios actualmente autorizados y dispositivos activos. Aplica preferencias y silenciamiento por lobby.
4. FCM entrega un aviso de actualización por dispositivo. El cuerpo excluye el texto del mensaje y otros datos privados. No se usan topics públicos por lobby.
5. Android comprueba la sesión y emite una invalidación local. Retrofit recupera los mensajes autorizados. El polling y la consulta al reanudar cubren los avisos perdidos.
6. CHAT-02 deberá validar egress, identidad de servidor, configuración IAM, expiración, reintentos, deduplicación y pruebas de revocación. También incorporará la dependencia Android de FCM y la gestión de `POST_NOTIFICATIONS` cuando corresponda.

Después de CHAT-02, quedan CHAT-03 para caché Room, CHAT-04 para encuestas y votaciones, CHAT-05 para ubicación compartida voluntariamente, CHAT-06 para moderación y reportes, y CHAT-07 para preparar v0.3.0.
