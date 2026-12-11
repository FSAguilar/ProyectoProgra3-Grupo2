# VamosPues · v0.2.5

<img src="app/src/main/ic_launcher-playstore.png" alt="Logo de VamosPues" width="128" />

## Descripción general

VamosPues es una aplicación Android para encontrar y organizar encuentros grupales como partidos de fútbol o vóley, salidas al cine y partidas de juegos de mesa. Es un proyecto académico de **Programación 3**. La versión **0.2.0** corresponde a la entrega P-13. La rama de integración P-09 conecta el dominio a SQLite Cloud mediante REST y conserva MVVM y las cachés auxiliares. [Integración final](docs/api/INTEGRACION_FINAL.md).

## Funcionalidades implementadas

- **Explorar** muestra lobbies públicos activos y permite filtrarlos por categoría. Las opciones de 2, 5 y 10 km requieren un origen válido para aplicar el filtro.
- **Crear lobby** usa el catálogo remoto y publica el encuentro con fecha, hora, lugar, privacidad, tipo de acceso y cupo.
- **Detalle** muestra el estado, las personas inscritas y los cupos disponibles. Admite inscripción directa, solicitud con aprobación, cancelación y resolución de solicitudes por el organizador. Se puede usar un código de invitación privada desde Perfil.
- **Mis lobbies** separa los encuentros creados de las participaciones de la cuenta activa. Los registros se conservan entre sesiones.
- **Firebase Authentication** gestiona el acceso con correo verificado. Las cuentas activas con rol de revisor o administrador pueden aprobar o rechazar publicaciones pendientes.
- **Ubicación** ofrece búsqueda, autocompletado y selección de lugares en Crear lobby, además de mapas estáticos. Detalle ofrece «Cómo llegar» para destinos públicos mediante una aplicación de mapas compatible.
- **Feriados y pronósticos** muestran avisos para la fecha elegida al crear y un pronóstico para la hora del encuentro público en Detalle, cuando hay datos disponibles.
- **Check-in demo** muestra un patrón QR local. En modo normal, la pantalla lee el estado remoto de la participación cuando está disponible.
- **Sin conexión**, el dominio muestra un error y permite reintentar. Las consultas auxiliares pueden recuperar caché según la retención de cada proveedor.

## Tecnologías

- Kotlin, Jetpack Compose, Material 3, Navigation Compose y AndroidX SplashScreen.
- MVVM, AndroidX Lifecycle, Kotlin Coroutines, StateFlow y Flow.
- Retrofit, Gson y OkHttp para las integraciones REST.
- Room y KSP para persistencia y generación de código.
- JUnit, AndroidX Test y MockWebServer para las pruebas.

## Arquitectura MVVM

| Componente | Responsabilidad |
|---|---|
| View | Los composables renderizan el estado y envían eventos. Los grafos conectan pantallas, argumentos y dependencias. |
| ViewModel | Coordina eventos, validación de presentación y operaciones asíncronas. Expone el estado observable. |
| UiState | Representa contenido, carga, errores y otros estados que necesita la pantalla. |
| Repository | Aplica las reglas de acceso y escritura, coordina lecturas y comandos de SQLite Cloud para el dominio y usa Room en las cachés auxiliares. |
| RemoteDataSource | Ejecuta la consulta a un proveedor y traduce fallos de red o de respuesta. |
| ApiService | Declara las operaciones HTTP de Retrofit. VamosPues deriva un cliente OkHttp con Bearer aislado para su origen. |
| DTO | Representa el formato de la respuesta externa. |
| Mapper | Convierte entre DTO, modelo y entidad según el flujo y rehidrata los agregados persistidos. |
| Model | Define el dominio, incluidas las relaciones y reglas de lobbies y participaciones. |
| Entity | Define los registros de cada tabla Room. |
| DAO | Declara lecturas observables, escrituras y operaciones transaccionales. |
| Database | Agrupa entidades y DAO, versiona el esquema y aplica las migraciones correspondientes. |

`VamosPuesDependencias` es el contenedor de inyección manual. Comparte los repositorios de lobbies, ubicación, calendario, clima y QR, junto con una sesión remota de prueba en memoria. Las factories entregan esas dependencias a los ViewModels.

```mermaid
flowchart LR
    Nav["Navigation Compose"] --> View["View · Compose"]
    View -->|eventos| VM["ViewModel"]
    VM -->|StateFlow de UiState| View
    DI["VamosPuesDependencias"] -->|factories| VM
    DI --> Repo["Repository"]
    VM --> Repo
    Repo --> Remote["RemoteDataSource"]
    Remote --> Service["ApiService · Retrofit y OkHttp"]
    Service --> API["Proveedor REST"]
    API -->|JSON / DTO| Remote
    Repo --> Mapper["Mappers · DTO, modelo y entidad"]
    Repo -->|lecturas y escrituras| DAO["DAO"]
    DAO --> Room["Database · Room"]
    DAO -->|Flow| Repo
    Repo -->|QR en PNG| Cache["Caché interna de archivos"]
```

## APIs REST

| Proveedor | Uso en la app | Almacenamiento y atribución |
|---|---|---|
| SQLite Cloud | 26 operaciones para usuarios, categorías, lobbies, moderación y participaciones. | Fuente del dominio remoto. [OpenAPI 0.3.0](docs/api/openapi.yaml). |
| [Geoapify](https://www.geoapify.com/) | Búsqueda y autocompletado en Crear lobby. Mapas estáticos en Crear lobby y Detalle. | Los resultados de búsqueda se guardan en `location.db`. Las imágenes del mapa se muestran al cargarlas. Créditos a Geoapify, [OpenStreetMap](https://www.openstreetmap.org/copyright) y la fuente indicada por el resultado. |
| [Calendarific](https://calendarific.com/) | Feriados para la fecha seleccionada en Crear lobby. | Resultados por país y año en `calendar.db`. La interfaz muestra «Powered by Calendarific». |
| [Open-Meteo](https://open-meteo.com/) | Pronóstico horario del encuentro público en Detalle, dentro del horizonte de siete días. | Pronósticos en `weather.db`. La interfaz muestra «Weather data by Open-Meteo.com». [Datos CC BY 4.0](https://creativecommons.org/licenses/by/4.0/). |
| [QR Server / goQR.me](https://goqr.me/api/) | Integración de generación de PNG conservada. Check-in demo muestra un patrón local. | Archivos en la caché interna de la app. Servicio de generación provisto por QR Server. |

## Persistencia de datos

| Base Room | Versión | Tablas | Responsabilidad y política |
|---|---:|---|---|
| `vamospues.db` | 1 | `usuarios`, `categorias`, `lobbies`, `participaciones` | Implementación histórica conservada para pruebas y referencia. El flujo normal usa SQLite Cloud. |
| `location.db` | 2 | `location_cache`, `location_cache_state` | Búsquedas de ubicación. Vigencia de 24 horas y retención de 30 días. |
| `calendar.db` | 1 | `holidays`, `holiday_cache_state` | Feriados por país y año. Vigencia de 7 días y retención de 30 días. |
| `weather.db` | 1 | `weather_cache`, `weather_cache_state` | Pronósticos por coordenadas. Vigencia de 60 minutos para una consulta completa y retención de 7 días. |

La vigencia determina cuándo una consulta puede requerir actualización. La retención permite recuperar caché anterior cuando el proveedor falla o falta conexión, según el repositorio. Las tres cachés de proveedores se pueden reconstruir. Los esquemas Room se versionan en [`app/schemas`](app/schemas/).

La integración de QR Server conserva su caché de PNG en `cacheDir/qr_demo`, fuera de Room. El repositorio reutiliza archivos válidos sin un vencimiento propio por fecha. La recarga puede forzarse y la caché puede limpiarse.

## Estructura del proyecto

```text
app/
├── schemas/                 Esquemas Room exportados
└── src/
    ├── main/java/com/upb/vamospues/
    │   ├── Config.kt
    │   ├── MainActivity.kt
    │   ├── model/           Modelos y reglas del dominio
    │   ├── data/
    │   │   ├── remote/      ApiServices, DTO y fuentes remotas
    │   │   ├── local/       Bases Room, entidades, DAO y migraciones
    │   │   ├── mappers/     Conversión y rehidratación de datos
    │   │   ├── lobbies/     Contratos de repositorio e identidad
    │   │   ├── *Repository.kt
    │   │   └── VamosPuesDependencias.kt
    │   └── ui/
    │       ├── screens/     Pantallas, ViewModels y UiStates por flujo
    │       ├── components/  Componentes visuales reutilizables
    │       ├── navigation/  Rutas y grafos de navegación
    │       └── theme/       Tema Material 3 claro y oscuro
    ├── test/                Pruebas JVM y fixtures
    └── androidTest/         Pruebas instrumentadas
```

[Contratos de integración](docs/CONTRATOS_INTEGRACION.md) · [Integración meteorológica](docs/INTEGRACION_CLIMA.md) · [Referencias de diseño](docs/referencias/)

## Instalación y configuración

1. Clona el repositorio y abre la carpeta raíz en Android Studio.

   ```bash
   git clone https://github.com/FSAguilar/ProyectoProgra3-Grupo2.git
   cd ProyectoProgra3-Grupo2
   ```

2. Instala Android SDK Platform 37, selecciona un JDK 17 o posterior compatible con Gradle y sincroniza el proyecto. El repositorio utiliza AGP 9.5.1 y Gradle Wrapper 9.6.0. El módulo establece `compileSdk = 37`, `targetSdk = 37` y `minSdk = 24`. Para ejecutar la app, usa un dispositivo o emulador con Android 7.0 o posterior. [Compatibilidad de AGP 9.5](https://developer.android.com/build/releases/agp-9-5-0-release-notes).
3. Agrega estas propiedades a `local.properties` en la raíz junto a la configuración del SDK que genera Android Studio. Sustituye los valores de ejemplo por tus claves para habilitar las consultas a Geoapify y Calendarific.

   ```properties
   GEOAPIFY_API_KEY=TU_CLAVE
   CALENDARIFIC_API_KEY=TU_CLAVE
   MODO_DEMO=false
   ```

   Mantén ese archivo fuera de Git. Las claves auxiliares de Geoapify y Calendarific se incorporan a `BuildConfig` y se pueden extraer del APK.
4. Compila con `./gradlew assembleDebug` en macOS o Linux, o con `.\gradlew.bat assembleDebug` en Windows. Para instalar y abrir la app desde Android Studio, ejecuta la configuración `app`.

## Firma y entrega de release

Configura `keystore.properties` en la raíz a partir de [la plantilla](keystore.properties.example). Usa el keystore oficial custodiado por el equipo y guarda el archivo de propiedades, la llave y sus contraseñas en almacenamiento privado. Debug compila sin estas credenciales.

En Windows, ejecuta `.\gradlew.bat :app:bundleRelease` para entregar el AAB al docente y `.\gradlew.bat :app:assembleRelease` para preparar el APK de Firebase App Distribution. Verifica el AAB con `jarsigner` y `keytool`, y el APK con `apksigner`. Ambos deben tener la misma huella SHA-256 que el certificado oficial.

Para actualizar, conserva la llave y el `applicationId`, incrementa `versionCode` y vuelve a verificar los artefactos. Consulta la [guía de firma](docs/RELEASE_SIGNING.md) para los comandos y la [guía de distribución](docs/FIREBASE_APP_DISTRIBUTION.md) para los pasos de Firebase Console.

## Modo normal y modo demo

- **Normal** usa Firebase Authentication y las rutas vp2. Inicia sesión o crea una cuenta, verifica el correo y completa el perfil si la app lo solicita. Para la presentación, las funciones desplegadas manualmente deben estar asociadas a `vamospues_dbbuc.db`.
- **Revisión** está disponible en Perfil para cuentas activas con rol revisor o administrador.
- **Demo** se habilita con `MODO_DEMO=true` en `local.properties` y recompilando debug. Usa ejemplos y selectores de variantes para mostrar interacciones simuladas, incluido el QR de demostración. Demo y previews usan datos de ejemplo y no consultan SQLite Cloud.

## Navegación

| Ruta | Pantalla y disponibilidad |
|---|---|
| `explorar` | Inicio con lobbies públicos activos y acceso a Crear lobby. |
| `misLobbies` | Pestañas de lobbies creados y participaciones. |
| `crearLobby` | Creación persistente con ubicación y aviso de feriados. |
| `moderacion/{lobbyId}` | Resultado de publicación asociado al ID guardado en modo normal. En demo el argumento selecciona la variante visual. |
| `detalle/{lobbyId}` | Detalle autorizado desde Explorar, Mis lobbies o el resultado de publicación. El menú incluye Reportar, con envío remoto pendiente y hoja de ejemplo en demo. |
| `checkin/{lobbyId}` | Estado de asistencia desde Detalle. La generación de QR y los ejemplos de validación solo se usan en demo. |
| `perfil` | Perfil autenticado, historial, invitaciones y salida. |
| `admin` | Cola para revisores y administradores activos. Las demás funciones administrativas son de demostración. |
| `chat` | Pantalla provisional en modo normal y conversación de ejemplo en demo. |

## Pruebas

En macOS o Linux:

```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew compileReleaseKotlin
./gradlew connectedDebugAndroidTest
```

En Windows usa `.\gradlew.bat` con los mismos nombres de tarea. Para `connectedDebugAndroidTest`, inicia primero un emulador o conecta un dispositivo compatible con depuración habilitada.

Las pruebas unitarias usan JUnit y MockWebServer para simular respuestas HTTP. Las pruebas instrumentadas comprueban persistencia, migraciones y comportamiento de repositorios y ViewModels. Las consultas de conexión real son opt-in mediante `VAMOSPUES_GEOAPIFY_LIVE=true`, `VAMOSPUES_CALENDARIFIC_LIVE=true` o `VAMOSPUES_OPENMETEO_LIVE=true`. Geoapify y Calendarific requieren sus claves configuradas.

## Estado actual y trabajo futuro

La aplicación usa Firebase Authentication para la sesión y SQLite Cloud como fuente del dominio. El API no devuelve el código de invitación ni el karma del organizador en Detalle. Mis lobbies no incluye ubicación ni check-in propio. El trabajo futuro incluye:

- Cloud Firestore.
- Google Maps Compose y Fused Location Provider.
- Validación real de asistencia mediante QR y GPS.
- Chat remoto, reportes remotos y moderación mediante IA.

## Equipo y flujo de trabajo

En la primera fase, la **persona A** trabajó en tema, componentes, Explorar, Crear lobby, Moderación, Detalle y Reportar. La **persona B** trabajó en navegación, configuración, Check-in, Chat, Perfil y Administración.

En la segunda fase:

- **Persona A** — Geoapify y localizaciones.
- **Persona B** — Open-Meteo.
- **Persona C** — Calendarific, completado con apoyo de A.
- **Persona D** — QR Server y persistencia permanente.
- **P-13** — Integración final de las implementaciones.

`main` mantiene las entregas estables y `develop` reúne la integración del equipo. El trabajo se organiza en ramas `feature/<área>-<descripción>`, con commits acotados y Pull Requests revisados antes de integrar a `develop`. Las ramas `chore/release-<versión>` preparan cada lanzamiento desde `develop`.
