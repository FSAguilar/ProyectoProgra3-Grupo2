# Pruebas manuales de CHAT-01

Usa una copia de pruebas con las funciones de `dist` y la migración instaladas. Cada archivo JSON es el cuerpo de una petición POST con `Content-Type: application/json`. Sustituye `ID_TOKEN` en el cliente de pruebas por un token Firebase vigente de la cuenta indicada. Cambia `LOBBY_ID` por el identificador de la prueba. Los ejemplos no llevan parámetros de URL. Para el gateway usa las credenciales de pruebas aprobadas por el proyecto, según su configuración.

En los ejemplos de paginación sustituye ambos campos del cursor por los devueltos por `01` para ese mismo lobby. En los envíos nuevos utiliza UUID distintos. Para el duplicado conserva íntegro el body exitoso anterior y la misma identidad.

| Archivo | Función | Cuenta y condición | Resultado esperado | Efecto en SQLite |
| --- | --- | --- | --- | --- |
| 01-get-mensajes.json | vp2-get-mensajes | Organizador o participante confirmado, chat habilitado | 200 OK, página cronológica y metadatos de acceso | Solo lectura |
| 02-enviar-mensaje.json | vp2-enviar-mensaje | Ejecutar una vez como participante confirmado y otra como organizador, con UUID distintos | 201 CREATED, autor tomado del token y hora UTC del servidor | Una fila por UUID |
| 03-mensaje-vacio.json | vp2-enviar-mensaje | Miembro habilitado | 400 INVALID_MESSAGE | Sin inserción |
| 04-mensaje-demasiado-largo.json | vp2-enviar-mensaje | Miembro habilitado, el archivo incluye 2001 caracteres | 400 INVALID_MESSAGE | Sin inserción |
| 05-mensaje-duplicado.json | vp2-enviar-mensaje | Repetir el envío 02 con el actor, texto, lobby y UUID originales | 200 OK, mismo mensaje y hora | Continúa una fila |
| 06-usuario-no-autorizado.json | vp2-get-mensajes | Cuenta activa ajena; repetir con revisor y administrador ajenos | 403 FORBIDDEN | Solo lectura |
| 07-participacion-pendiente.json | vp2-get-mensajes | Participación pendiente; repetir con una rechazada | 403 FORBIDDEN | Solo lectura |
| 08-participacion-cancelada.json | vp2-get-mensajes | Participación cancelada | 403 FORBIDDEN | Solo lectura |
| 09-lobby-finalizado.json | vp2-get-mensajes | Organizador o confirmado de lobby finalizado | 200 OK, acceso SOLO_LECTURA | Solo lectura |
| 10-paginacion-anterior.json | vp2-get-mensajes | Miembro habilitado, más historial que la primera página | 200 OK, página anterior sin repetir el cursor | Solo lectura |
| 11-paginacion-nuevos.json | vp2-get-mensajes | Miembro habilitado, otro usuario acaba de enviar más mensajes | 200 OK, solo mensajes posteriores al cursor | Solo lectura |

## Comprobaciones complementarias

| Caso | Petición y cuenta | Resultado |
| --- | --- | --- |
| Cuenta suspendida o baneada | Repite 01 y 02 con un miembro de cada estado | 403 USER_INACTIVE, sin mensajes devueltos ni escritos |
| Token inválido o correo sin verificar | Usa un texto inválido como token en 01 y 02. Repite con token válido de cuenta sin verificar | 401 UNAUTHENTICATED o 403 EMAIL_NOT_VERIFIED |
| Escritura con lobby finalizado | Usa 02 con el lobby de 09 y otro UUID | 403 CHAT_READ_ONLY |
| Umbral y moderación | Usa 01 y 02 en un lobby activo con confirmados inferiores al mínimo y en un lobby bloqueado | Lectura de metadatos 200 con BLOQUEADO y cero mensajes. Escritura 403 CHAT_BLOCKED |
| Exclusión entre lobbies | Usa 06 con una cuenta confirmada en otro lobby. Intenta repetir un UUID del lobby original en un segundo lobby autorizado | 403 FORBIDDEN para lectura ajena y 409 ALREADY_EXISTS para colisión |
| Revocación durante el chat | Abre la conversación como participante. Cancela la participación desde los mecanismos de pruebas y repite 01 y 02 | 403 FORBIDDEN, la app vacía el historial al detectar la revocación |
| Límite de frecuencia | Con una cuenta sin actividad reciente, usa 02 con once UUID distintos en un minuto | Diez respuestas 201 y una 429 RATE_LIMITED. Repetir un UUID aceptado devuelve 200 |
| Escritores concurrentes | En staging, envía desde dos cuentas. Prueba también revocación concurrente con envío | Inserciones autorizadas ordenadas. Tras confirmarse la revocación, escrituras posteriores denegadas |
| Orden y cursores | Usa 10 y 11 con páginas sucesivas y verifica fechaHora e id | Orden ascendente, sin pérdidas ni duplicados. Cursores simultáneos o inválidos dan 400 INVALID_DATA |

Los JavaScript de `dist` son código de despliegue. Estos JSON son solicitudes. El gateway devuelve la respuesta de negocio en `data` cuando aplica su envoltorio. Swagger describe los contratos y permite preparar las solicitudes. La matriz indica qué verificar en SQLite.
