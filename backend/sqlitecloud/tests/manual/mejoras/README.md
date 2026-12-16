# Pruebas manuales de MEJ-01 a MEJ-08

Usar una copia aislada de SQLite Cloud con datos sintéticos. Reemplazar `ID_TOKEN` por un token vigente con correo verificado de la cuenta indicada. Sustituir los identificadores por registros de esa copia. Usar POST con `Content-Type: application/json` y las credenciales del gateway definidas para el entorno de pruebas. Conseguir un UUID nuevo al repetir un envío en otro escenario.

| JSON | Edge Function | Cuenta | Condición previa | HTTP | Código | Respuesta y efecto |
| --- | --- | --- | --- | --- | --- | --- |
| [01-eliminar-propio.json](01-eliminar-propio.json) | `vp2-eliminar-lobby` | Organizador | Lobby editable sin dependencias | 200 | `DELETED` | Borra únicamente el lobby. |
| [02-eliminar-ajeno.json](02-eliminar-ajeno.json) | `vp2-eliminar-lobby` | Ajeno | Lobby de otra cuenta | 403 | `FORBIDDEN` | Sin cambios. |
| [03-eliminar-dependencias.json](03-eliminar-dependencias.json) | `vp2-eliminar-lobby` | Organizador | Tiene participaciones, mensajes o reportes | 409 | `HAS_DEPENDENCIES` | Conserva todos los registros. |
| [04-eliminar-inexistente.json](04-eliminar-inexistente.json) | `vp2-eliminar-lobby` | Organizador | Identificador ausente en base | 404 | `LOBBY_NOT_FOUND` | Sin cambios. |
| [05-eliminar-estado.json](05-eliminar-estado.json) | `vp2-eliminar-lobby` | Organizador | Lobby finalizado | 409 | `INVALID_STATE` | Sin cambios. |
| [06-cancelar.json](06-cancelar.json) | `vp2-cancelar-lobby` | Organizador | Lobby activo con confirmados e historial | 200 | `UPDATED` | Marca canceladoEn y BLOQUEADO. Conserva dependencias. |
| [07-cancelar-ajeno.json](07-cancelar-ajeno.json) | `vp2-cancelar-lobby` | Ajeno | Lobby de otra cuenta | 403 | `FORBIDDEN` | Sin cambios. |
| [08-perfil-pendiente.json](08-perfil-pendiente.json) | `vp2-get-perfil-publico` | Organizador | La persona tiene solicitud pendiente | 200 | `OK` | Solo perfil autorizado y estadísticas verificadas. |
| [09-perfil-confirmado.json](09-perfil-confirmado.json) | `vp2-get-perfil-publico` | Organizador | La persona está confirmada | 200 | `OK` | Incluye CONFIRMADA en el perfil. |
| [10-perfil-ajeno.json](10-perfil-ajeno.json) | `vp2-get-perfil-publico` | Ajeno | Identificadores válidos de otro organizador | 403 | `FORBIDDEN` | Sin datos del perfil. |
| [11-perfil-no-disponible.json](11-perfil-no-disponible.json) | `vp2-get-perfil-publico` | Organizador | Usuario inexistente o sin relación | 404 | `USER_NOT_FOUND` | Sin datos del perfil. |
| [12-perfil-lobby-inexistente.json](12-perfil-lobby-inexistente.json) | `vp2-get-perfil-publico` | Cuenta activa | Lobby inexistente | 404 | `LOBBY_NOT_FOUND` | Sin cambios. |
| [13-aprobar.json](13-aprobar.json) | `vp2-revisar-lobby` | Revisor | Lobby pendiente | 200 | `UPDATED` | Activa el lobby. |
| [14-rechazar.json](14-rechazar.json) | `vp2-revisar-lobby` | Revisor | Lobby pendiente | 200 | `UPDATED` | Guarda motivo y bloquea la publicación. |
| [15-rechazo-motivo-vacio.json](15-rechazo-motivo-vacio.json) | `vp2-revisar-lobby` | Revisor | Lobby pendiente | 400 | `INVALID_DATA` | Se conserva pendiente. |
| [16-revision-no-autorizada.json](16-revision-no-autorizada.json) | `vp2-revisar-lobby` | Usuario | Lobby pendiente | 403 | `FORBIDDEN` | Sin cambios. |
| [17-revision-repetida.json](17-revision-repetida.json) | `vp2-revisar-lobby` | Administrador | Lobby ya revisado | 409 | `INVALID_STATE` | Sin cambios. |
| [18-reportar-lobby.json](18-reportar-lobby.json) | `vp2-crear-reporte` | Usuario | Lobby visible, sin reporte previo de esta cuenta | 201 | `CREATED` | Crea un reporte pendiente. |
| [19-reportar-mensaje.json](19-reportar-mensaje.json) | `vp2-crear-reporte` | Confirmado | Mensaje válido en su chat | 201 | `CREATED` | Guarda evidencia original acotada. |
| [20-reporte-motivo-invalido.json](20-reporte-motivo-invalido.json) | `vp2-crear-reporte` | Confirmado | Mensaje válido | 400 | `INVALID_DATA` | Sin cambios. |
| [21-reporte-mensaje-inexistente.json](21-reporte-mensaje-inexistente.json) | `vp2-crear-reporte` | Usuario | Mensaje inexistente | 404 | `MESSAGE_NOT_FOUND` | Sin cambios. |
| [22-reporte-sin-chat.json](22-reporte-sin-chat.json) | `vp2-crear-reporte` | Ajeno | Mensaje válido de un chat sin acceso | 403 | `FORBIDDEN` | Sin cambios. |
| [23-reporte-duplicado.json](23-reporte-duplicado.json) | `vp2-crear-reporte` | Confirmado | Repetir caso 19 con la misma cuenta y mensaje | 409 | `ALREADY_EXISTS` | Permanece el reporte anterior. |
| [24-listar-reportes.json](24-listar-reportes.json) | `vp2-get-reportes` | Administrador | Hay reportes | 200 | `OK` | Página sin evidencia ni denunciante. |
| [25-detalle-reporte.json](25-detalle-reporte.json) | `vp2-get-reporte` | Administrador | Reporte existente | 200 | `OK` | Incluye solo evidencia de ese reporte. |
| [26-resolver-reporte.json](26-resolver-reporte.json) | `vp2-resolver-reporte` | Administrador | Reporte pendiente | 200 | `UPDATED` | Guarda el resultado RESUELTO y su motivo. |
| [27-resolver-sin-permiso.json](27-resolver-sin-permiso.json) | `vp2-resolver-reporte` | Revisor | Reporte pendiente | 403 | `FORBIDDEN` | Sin cambios. |
| [28-descartar-reporte.json](28-descartar-reporte.json) | `vp2-resolver-reporte` | Administrador | Otro reporte pendiente | 200 | `UPDATED` | Guarda el resultado DESCARTADO. |
| [29-chat-lectura.json](29-chat-lectura.json) | `vp2-get-mensajes` | Organizador o confirmado | Repetir con 0 y 1 confirmados, finalizado, cancelado y después de una baja | 200 | `OK` | minimoConfirmados es 1. Acceso según MEJ-08 y autorización vigente. |
| [30-chat-envio.json](30-chat-envio.json) | `vp2-enviar-mensaje` | Organizador o confirmado | Lobby activo, lleno o en proceso con 1 confirmado | 201 | `CREATED` | Inserta una sola fila. Repetir el mismo body da 200 OK. |
| [31-chat-envio-bloqueado.json](31-chat-envio-bloqueado.json) | `vp2-enviar-mensaje` | Organizador | Ningún confirmado, con o sin historial previo | 403 | `CHAT_BLOCKED` | Conserva historial y rechaza el envío. |
| [32-chat-solo-lectura.json](32-chat-solo-lectura.json) | `vp2-enviar-mensaje` | Confirmado | Lobby finalizado o cancelado | 403 | `CHAT_READ_ONLY` | Sin cambios. |
| [33-leer-motivo.json](33-leer-motivo.json) | `vp2-get-lobby` | Organizador | Lobby rechazado con motivo | 200 | `OK` | motivoRechazo contiene el texto guardado. |
| [34-participantes.json](34-participantes.json) | `vp2-get-participaciones` | Organizador | Lobby con solicitudes y confirmaciones | 200 | `OK` | Filas incluyen reputacionKarma. Un no propietario solo ve su propia fila. |
| [35-mis-lobbies.json](35-mis-lobbies.json) | `vp2-get-mis-lobbies` | Organizador | Hay un lobby propio cancelado | 200 | `OK` | La fila conserva BLOQUEADO y devuelve canceladoEn. |
| [36-corregir-rechazo.json](36-corregir-rechazo.json) | `vp2-actualizar-lobby` | Organizador | Lobby futuro rechazado con motivo. Sustituye CATEGORIA_ID y conserva valores válidos para el lobby | 200 | `UPDATED` | Devuelve el lobby a PENDIENTE_MODERACION. |
| [37-chat-lobby-eliminado.json](37-chat-lobby-eliminado.json) | `vp2-get-mensajes` | Organizador | Id eliminado por la prueba 01 | 404 | `LOBBY_NOT_FOUND` | Sin acceso a conversación. |
| [38-chat-sin-acceso.json](38-chat-sin-acceso.json) | `vp2-get-mensajes` | Ajeno o participante dado de baja | Lobby y mensajes existentes | 403 | `FORBIDDEN` | No expone el historial. |

Para probar la revisión de una edición, usa el caso 36 sobre un lobby público aprobado con plazas disponibles y al menos una participación confirmada. Conserva los valores vigentes y cambia el título o la descripción. Comprueba `PENDIENTE_MODERACION`, la ausencia en Explorar y la conservación de la participación y el historial del chat. Repite el mismo JSON para comprobar que el estado queda igual. Aprueba con el caso 13. Con plazas el lobby vuelve a `ACTIVO` y a Explorar. Si todos los cupos están ocupados, queda `LLENO`.

Para verificar integridad tras cancelar, comparar los conteos de `participaciones`, `mensajes` y `reportes` antes y después. Para verificar la baja del último confirmado, usa la operación de cancelación de participación en la copia y repite 29 y 31. Para reactivar, confirma a otra persona y repite 29 y 30 con un UUID nuevo. Verificar con el solicitante anterior que la lectura devuelve `FORBIDDEN`.
