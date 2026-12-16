# CHAT-01 · Chat grupal de VamosPues

Cada lobby tiene una conversación de texto. SQLite Cloud guarda los mensajes y decide los permisos. Android mantiene el historial cargado en la memoria del ViewModel de cada destino. El modo demo sigue utilizando FakeData, votaciones y ubicación simuladas.

## Archivos y responsabilidades

| Capa | Rutas | Responsabilidad |
| --- | --- | --- |
| SQLite | `backend/sqlitecloud/sql/004_mensajes.sql`, `verificar_mensajes.sql` | Tabla, claves, orden e índices. |
| Edge Functions | `backend/sqlitecloud/edge-functions/vp2-get-mensajes.js`, `vp2-enviar-mensaje.js`, `_shared/vp2-chat.js` | Autorización durante la transacción, paginación, idempotencia y frecuencia. Se agregaron rutas al generador y los dos bundles a `dist`. |
| API | `docs/api/openapi.yaml`, `backend/sqlitecloud/tests/manual/chat/` | Esquemas HTTP y solicitudes independientes para pruebas manuales. |
| Dominio y datos | `model/MensajeChat.kt`, `data/chat/`, `data/remote/vamospues/chat/` | Modelo temporal, cursores, conversión del contrato, sesión y señal de invalidación por lobby. Reutiliza Retrofit, el envelope y Resultado. |
| Presentación | `ui/screens/chat/ChatViewModel.kt`, `ChatViewModelFactory.kt`, `ChatUiState.kt`, `ChatScreen.kt` | Borrador, polling, historial, estados y Compose. |
| Integración Android | `data/VamosPuesDependencias.kt`, `ui/navigation/{Rutas,NavGraph,ChatGraph,DetalleGraph}.kt`, `AndroidManifest.xml` | Dependencias, rutas con lobbyId y aviso al recuperar una red validada. La pestaña Chat reutiliza Mis Lobbies para elegir conversación. |
| Pruebas | `backend/sqlitecloud/tests/vp2-contract.test.js` y dos clases JUnit de chat | Contrato y SQLite en memoria, Retrofit frente a MockWebServer, lógica reactiva con tiempo virtual. |

Los caminos Android de la tabla son relativos al paquete `com.upb.vamospues` bajo `app/src/main/java`, salvo el manifest.

## Autorización y ciclo del lobby

El backend valida el Firebase ID Token, correo verificado y perfil SQLite activo. El UID es `usuarios.id`. Solo el organizador o un participante confirmado puede consultar el estado y, cuando corresponde, la conversación. El verificador heredado valida firma y vigencia del ID Token. La revocación en SQLite se aplica en cada operación, mientras que la detección inmediata de la revocación de tokens en Firebase mantiene la limitación del verificador vp2. El rol de administración o revisión mantiene los mismos requisitos de membresía.

El mínimo provisional es `min(6, cupoMaximo)`. Al crear un lobby se guarda `organizadorId`, sin crear una fila de participación. El alta rechaza la inscripción del organizador. El umbral usa las filas `CONFIRMADA` y permite ocupar todas las plazas anunciadas. El organizador por lo general queda fuera de ese conteo. Si hay una confirmación histórica del organizador, cuenta una vez porque ocupa una plaza según la lógica vigente de cupos. El servidor devuelve el mínimo, los confirmados y el motivo de bloqueo para que la UI refleje la política vigente.

Los estados ACTIVO, LLENO y EN_PROCESO permiten lectura y escritura una vez alcanzado el umbral. FINALIZADO permite solo lectura a miembros autorizados, con independencia del umbral actual. En estado BLOQUEADO o PENDIENTE_MODERACION se devuelven únicamente los metadatos de bloqueo a miembros autorizados. La revocación de una participación o cuenta deniega la próxima operación. La validación de identidad comparte la transacción SQL con la lectura o el envío en el runtime existente. El envío usa transacción de escritura inmediata.

## Persistencia, consulta y envío

La tabla `mensajes` guarda un UUID, el lobby, el autor, texto y fecha UTC de servidor en formato ISO con tres decimales. SQLite elimina los mensajes si se elimina su lobby y restringe la eliminación de un usuario con mensajes asociados. El nombre se toma de `usuarios` al leer, por lo que refleja cambios de perfil. El límite HTTP cuenta hasta 2000 puntos de código Unicode después de quitar espacios exteriores.

El orden es `(fechaHora, id)`. La fecha de cada inserción crece al menos un milisegundo respecto del último mensaje del lobby, incluso si el reloj empata o retrocede. Así, una inserción posterior siempre queda después del cursor ya leído. El backend limita a diez envíos nuevos por minuto por cuenta. Un reintento con el mismo UUID, lobby, autor y texto devuelve la fila anterior sin consumir otra plaza en la ventana de frecuencia. El mismo identificador en otra operación se rechaza.

Ambos endpoints usan POST bajo `/v2/functions/`, con `{firebaseToken, datos}` y el envelope de negocio `success/code/message/payload`. `vp2-get-mensajes` devuelve los últimos 50 por defecto, admite hasta 100 y exige como máximo uno de `antes` o `despues`. Las páginas siempre se entregan en orden ascendente. `hayMas` es direccional. `vp2-enviar-mensaje` devuelve 201 al insertar y 200 ante un reintento idempotente.

Android muestra la hora local y agrupa por fecha. El UUID del envío incierto permanece en memoria y se reutiliza si se reintenta con el mismo texto. El borrador se vacía al confirmar el envío. Los errores transitorios preservan el historial y el borrador. Las denegaciones revocan el acceso local y descartan el historial privado. Un cambio de identidad cancela el ámbito de la conversación anterior aunque la cuenta vuelva con el mismo UID.

## Actualización y pruebas

La entrada de navegación activa el polling solo en estado RESUMED. Mientras hay acceso se consulta cerca de cada cinco segundos, con consultas serializadas y backoff de hasta un minuto. Los avisos se consolidan por lobby. Enviar, reanudar o recuperar una red validada adelanta la consulta. Un chat a la espera del mínimo consulta cada 30 segundos. Una denegación o un bloqueo por estado deja la consulta a la espera de una invalidación, un reintento o una nueva entrada en primer plano. Los mensajes anteriores se cargan bajo demanda y los IDs estables preservan la posición al ampliar el historial. La aplicación conserva la posición cuando el usuario está leyendo mensajes anteriores y llegan mensajes ajenos.

| Verificación local | Resultado |
| --- | --- |
| `gradlew.bat :app:testDebugUnitTest` | Salida 0. 174 casos, 171 aprobados, 3 consultas externas opcionales omitidas y 0 fallos. Los seis casos Android del chat pasaron. |
| `gradlew.bat :app:assembleDebug` | Salida 0. |
| `gradlew.bat :app:assembleRelease` | Salida 0 con firma local y tarea R8. `apksigner verify --verbose` devolvió 0 y verificó la firma APK v2. |
| `gradlew.bat :app:lintDebug`, también con `--no-configuration-cache` | Salida 1 en la configuración preexistente de instrumentación. `debugAndroidTestRuntimeClasspath` no resuelve `androidx.compose.ui:ui-test-junit4`. |
| Contratos de backend | Pasaron tres casos nuevos de chat y siete regresiones de vp2, ejecutados con los artefactos en SQLite en memoria y claves sintéticas. El ejecutable `node` no estaba en el PATH de Windows. Se usó el runtime local Node para ejecutar los cuerpos de prueba y el generador se contrastó con la salida versionada. |
| OpenAPI | Android Studio abrió y analizó el YAML sin errores de archivo. |

Los casos unitarios y de contrato están versionados. La [guía de despliegue](CHAT_DEPLOYMENT.md) explica cómo repetir la verificación y comprobar el gateway, los estados entre cuentas y el APK firmado. La verificación con dispositivos reales queda pendiente hasta desplegar los endpoints. El diseño de FCM está en [CHAT_FCM.md](CHAT_FCM.md). Las encuestas, archivos, ubicación, moderación y caché de chat quedan para fases posteriores.

La preview clara de conversación mantiene burbujas, banner, encuesta y campo de escritura. La paleta lavanda, AuroraBackground, cabecera con flecha y bordes redondeados vienen del diseño implementado en la app. Las capturas Figma usan tonos cálidos y una cabecera más compacta. La barra de pestañas se monta en el grafo global y queda fuera de la preview aislada. En modo real aparecen fechas locales, acceso denegado, carga de historial y progreso de envío. La encuesta y el acceso de ubicación quedan en el modo demo.

## Diagramas

```mermaid
classDiagram
    ChatViewModelFactory --> ChatViewModel
    ChatViewModel --> ChatRepository
    RemoteChatRepository ..|> ChatRepository
    RemoteChatRepository --> CoordinadorSesion
    RemoteChatRepository --> ChatRemoteDataSource
    ChatRemoteDataSource --> ChatApiService
    ChatRemoteDataSource --> ProveedorIdToken
    ChatRepository --> PaginaChat
    PaginaChat --> MensajeChat
    ChatViewModel --> ChatPantalla
    ChatPantalla --> ChatUiState
```

```mermaid
flowchart LR
    Screen[ChatScreen] <--> VM[ChatViewModel]
    VM <--> Repo[RemoteChatRepository]
    Repo --> Sesion[CoordinadorSesion]
    Repo --> DS[ChatRemoteDataSource]
    DS --> Retrofit[ChatApiService y RetrofitClient]
    Retrofit --> Edge[Funciones vp2]
    Edge --> DB[(SQLite Cloud)]
    Edge --> Keys[Claves públicas Firebase]
```

```mermaid
erDiagram
    USUARIOS ||--o{ LOBBIES : organiza
    USUARIOS ||--o{ PARTICIPACIONES : registra
    LOBBIES ||--o{ PARTICIPACIONES : admite
    LOBBIES ||--o{ MENSAJES : contiene
    USUARIOS ||--o{ MENSAJES : escribe
    MENSAJES {
        TEXT id PK
        TEXT lobbyId FK
        TEXT autorId FK
        TEXT texto
        TEXT fechaHora
    }
```

```mermaid
sequenceDiagram
    participant C as ChatScreen
    participant V as ChatViewModel
    participant R as RemoteChatRepository
    participant E as vp2-enviar-mensaje
    participant D as SQLite Cloud
    C->>V: Enviar borrador
    V->>R: Enviar con UUID
    R->>E: POST autenticado
    E->>D: Transacción, permisos, UUID y frecuencia
    D-->>E: Mensaje confirmado
    E-->>R: CREATED u OK
    R-->>V: Mensaje de dominio
    V-->>C: Historial actualizado y borrador limpio
    V->>R: Invalidar lobby
```

```mermaid
sequenceDiagram
    participant C as ChatScreen
    participant V as ChatViewModel
    participant R as RemoteChatRepository
    participant E as vp2-get-mensajes
    participant D as SQLite Cloud
    C->>V: Destino visible
    V->>R: Obtener página o cursor
    R->>E: POST autenticado
    E->>D: Validar acceso y consultar página
    D-->>E: Filas y acceso
    E-->>R: Página y metadatos
    R-->>V: Mensajes y cursores
    V-->>C: Estado y días locales
```

```mermaid
flowchart TD
    Req[Solicitud vp2] --> Auth{Token, correo y cuenta activa}
    Auth -- No --> Denegado[Acceso denegado]
    Auth -- Sí --> Lobby{Existe el lobby}
    Lobby -- No --> Ausente[LOBBY_NOT_FOUND]
    Lobby -- Sí --> Miembro{Organizador o confirmado}
    Miembro -- No --> Denegado
    Miembro -- Sí --> Final{Finalizado}
    Final -- Sí --> Lectura[Solo lectura]
    Final -- No --> Umbral{Estado habilitado y mínimo alcanzado}
    Umbral -- Sí --> Activo[Lectura y escritura]
    Umbral -- No --> Bloqueado[Chat bloqueado]
```
