# Implementación de MEJ-01 a MEJ-08

| Mejora | Android | Backend |
| --- | --- | --- |
| 01 | Menú del organizador con edición de título y descripción, gestión, cancelación y eliminación cuando están permitidas. Confirmación, progreso, errores y refresco de listas por invalidación del repositorio. | Cancelación guarda `canceladoEn` sobre el estado compatible `BLOQUEADO`. La eliminación comprueba participaciones, mensajes y reportes en la misma transacción. |
| 02 | Perfil contextual de solo lectura con iniciales, Karma, estado y estadísticas. La solicitud se abre desde la gestión. | Valida identidad activa, propiedad del lobby y participación. Solo publica ID, nombre, Karma y conteos verificables. |
| 03 | Hoja de gestión con filtros de estado, tarjetas, consultas, carga y acciones según cupos y reglas. | Reutiliza la aceptación y rechazo de solicitudes. Agrega Karma en la consulta existente, sin peticiones por fila. |
| 04 | Cabecera, burbujas, avatares, horas, agrupación de cinco minutos y paleta temática basada en ID. Acción de reportar en el menú del mensaje ajeno. | `organizadorId` se agrega a la página sin duplicarlo en mensajes. |
| 05 | Cola con tarjetas y motivo obligatorio para rechazar. El organizador ve el motivo real y puede corregir el texto. | Guarda un motivo de hasta 500 caracteres. Una edición de contenido devuelve a revisión los lobbies aprobados y los rechazos documentados. Una nueva aprobación recupera ACTIVO o LLENO según el cupo vigente. |
| 06 | Panel con reportes, revisión y filtros según rol. El detalle muestra evidencia, estado y acciones de resolución disponibles. | Administradores gestionan reportes. Revisores gestionan la cola de publicaciones. |
| 07 | Hojas de envío para lobby y mensaje, con validación, progreso y resultado. Lista administrativa paginada y confirmación de resolución. | Guarda evidencia acotada, limita diez reportes por hora, deduplica por denunciante y contenido, registra responsable, momento y motivo. |
| 08 | Bloqueo por cero confirmados en demos y UI real. Historial disponible en solo lectura cuando existe. | Lectura y escritura comparten `minimoConfirmados = 1`, excluyen al organizador y conservan historial al bajar de un confirmado a cero. |

## Arquitectura y archivos

- Los grafos conectan destinos Compose con ViewModels y `VamosPuesDependencias`. `RemoteLobbyRepository` conserva la invalidación de lecturas después de cambios.
- `GestionContenidoRepository.kt` reutiliza la sesión de Firebase, Retrofit, `ApiEnvelope` y `Resultado` para perfiles y reportes. `AdminRemotoViewModel.kt` y `ReporteRemotoViewModel.kt` mantienen las operaciones fuera de los composables.
- Los flujos modificados están en `ui/navigation` y `ui/screens/{detalle,chat,moderacion,admin,reportar,mislobbies}`. Las vistas nuevas incluyen `GestionParticipantesSheet.kt`, `AdminRemotoScreen.kt` y `ReporteRemotoSheet.kt`.
- El backend incorpora las funciones y bundles de [la guía de despliegue](MEJORAS_DEPLOYMENT.md#3-funciones-y-permisos), dos migraciones y las [pruebas de contrato](../backend/sqlitecloud/tests/vp2-contract.test.js). OpenAPI y los [JSON manuales](../backend/sqlitecloud/tests/manual/mejoras/README.md) documentan los contratos.
- CHAT-01 conserva polling, paginación, sesión, idempotencia y los mensajes existentes. Los confirmados pueden leer el chat de un lobby finalizado o cancelado. Tras perder al último confirmado, solo el organizador conserva acceso al historial. Una nueva confirmación vuelve a permitir escritura cuando el estado lo admite.

## Datos y autorización

Un rechazo con motivo pertenece a moderación. Una cancelación guarda una fecha aparte y conserva participaciones, check-ins y mensajes. Los perfiles de solicitantes requieren vínculo real y omiten correo, tokens, ubicación y privilegios. Los conteos corresponden a lobbies organizados finalizados y actividades finalizadas con confirmación y check-in.

La evidencia de un reporte es una instantánea del texto del mensaje o descripción del lobby, limitada a 2.000 caracteres. Los IDs del contenido original permanecen como referencias sin cascada hacia el reporte. El administrador ve la evidencia de la denuncia consultada. El esquema conserva internamente la identidad del denunciante para deduplicación y frecuencia. El cliente administrativo no recibe ese campo. La resolución cambia el estado del reporte y guarda su motivo.

## Diseño

Se consultaron las láminas actualizadas de Detalle, Reportar, Chat, Perfil, Moderación, Administración y los componentes y tokens de Honey Mist. El árbol de estados Compose conserva Light y Dark y el fondo Aurora global. La gestión de participantes y el perfil contextual adaptan componentes del detalle y el perfil porque carecen de frame dedicado. Chat agrega colores, avatares, etiqueta y agrupación solicitados. Las tarjetas de revisión sin datos de IA omiten los chips de riesgo. [Figma actualizado](https://www.figma.com/design/fJXJWiEzee4DgOcU6BdFvV?node-id=2002-201)

## Pruebas y límites

- Backend: 18 pruebas pasaron en SQLite en memoria con tokens sintéticos. Se verificaron 31 bundles y su correspondencia con OpenAPI.
- Android: 178 pruebas registradas, 175 aprobadas y 3 de servicios externos omitidas. Hay cobertura adicional para identidad del autor, agrupación, historial, reactivación y mapeo de perfiles y reportes.
- Ambos APK compilaron. El release ejecutó R8 y `apksigner` verificó su firma v2.
- Lint: `lintDebug --offline --no-configuration-cache` pasó con 86 advertencias y una sugerencia. Se alineó el classpath de Android Test con el BOM de Compose existente para resolver `ui-test-junit4`.
- Figma y Compose Preview: se revisaron el chat Light y Dark, el bloqueo por cero confirmados, el chat vacío, los estados vacío, carga y error del panel y el error de reportar con borrador. La conversación incorpora avatares y horas separadas. La versión real conserva el campo de envío y limita las encuestas a demo.
- El dispositivo tenía una sesión de la app abierta y el APK debug apunta al modo real. La prueba del nuevo teclado, la navegación con cuentas de prueba y las peticiones al gateway quedan para el entorno aislado de la guía de despliegue.

Consulta la [guía de despliegue](MEJORAS_DEPLOYMENT.md) para pruebas manuales y compatibilidad.

El panel registra resolución y descarte. La suspensión de cuentas y eliminación de contenido desde reportes aún requieren su propio contrato administrativo, auditoría y tratamiento de la eliminación en el polling. Los filtros globales de palabras e IA carecen de persistencia y se muestran como indisponibles. Las publicaciones rechazadas antes de persistir motivos pueden carecer de motivo. La edición contextual actual cubre título y descripción.
