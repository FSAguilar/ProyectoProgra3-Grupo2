# VamosPues — Manual actualizado de APIs REST, SDK y persistencia

**Revisión 2 — Adaptación al código de `develop`**  
**Base analizada:** [commit 5ff02d5](https://github.com/FSAguilar/ProyectoProgra3-Grupo2/tree/5ff02d595af09f279566e2e2787af210b9399225).

**Equipo:** cuatro integrantes (A, B, C y D).  
**Arquitectura:** Kotlin, Jetpack Compose, MVVM, Retrofit, Gson, OkHttp, Room, KSP, Coroutines y StateFlow.  
**Referencias:** [Practica-APIs (Curio)](https://github.com/nachocar64/Practica-APIs), PokeApiEjemplo (Pokédex), [VamosPues](https://github.com/FSAguilar/ProyectoProgra3-Grupo2).

Los prompts son autocontenidos: los agentes de Android Studio no necesitan acceder a los proyectos de referencia. Copiar primero el contexto general y después los prompts asignados, uno por uno. No hay horarios ni estimaciones de duración.

> Manual histórico. El diagnóstico de la sección 0, las firmas propuestas y los pasos de integración de la sección 9 reflejan la base `5ff02d5`. Para el código integrado consulta `docs/CONTRATOS_INTEGRACION.md` y `docs/INTEGRACION_CLIMA.md`.

## 0. Diagnóstico de develop y alcance acordado

Esta guía sustituye la versión anterior. Conserva los identificadores P-00 a P-19, pero incorpora la lógica que falta en los Graphs, los estados reales, las relaciones de Room y la adaptación de las pantallas existentes. Antes de trabajar, comparar el HEAD local con el commit analizado; si la remodelación avanzó, conservar los cambios más recientes.

| Evidencia en develop | Consecuencia para la implementación |
|---|---|
| `Config.MODO_DEMO = true`; `DemoEstadoSelector` en varias pantallas | Separar demostración de funcionamiento normal; ocultar selectores en release y por defecto en debug. |
| `CrearLobbyScreen`: formulario con valores de ejemplo, mapa placeholder de 140 dp y callback `onPublishSuccess()` sin datos | En modo normal comenzar vacío, obtener ubicación real, validar y persistir antes de navegar. |
| `CrearLobbyGraph` envía `PENDIENTE_REVISION` a una ruta de moderación basada en estado | Navegar usando el ID del lobby guardado; observar su estado real. |
| `Ubicacion` ya tiene latitud, longitud, nombreLugar, direccion y referencia; `calcularDistanciaA()` devuelve 0 | Reutilizar modelo; implementar distancia en metros. |
| `ExplorarScreen` filtra categoría, pero no radio; distancias 1,2/3,4 km fijas | Filtrar por distancia real solo con origen válido; no inventar distancias ni ocultar lobbies por falta de GPS. |
| `DetalleGraph` usa FakeData, `unidoDemo` y solicitudes simuladas | Operaciones persistidas y acción derivada de `accionPorDefecto()` con reglas corregidas. |
| `UbicacionBlock` tiene botón Cómo llegar; callback actual muestra Snackbar de demo | Mapa estático en la sección existente; abrir aplicación externa mediante Intent con destino público autorizado. |
| `CheckInScreen` dibuja `MatrizQrDemo`; `CheckInGraph` simula escaneo/GPS y temporizador de 102 s | QR Server para demostración, no prueba de asistencia; retirar simulación de éxito de modo normal. |
| `Lobby` empieza en `PendienteModeracion`; listas privadas de participaciones y transiciones controladas | Restaurar agregados desde Room sin repetir comandos de negocio. Persistir relaciones y estados. |
| `NavGraph` empieza en Explorar; `FakeData.usuarioActual` se usa en varias rutas | Sesión local explícita de pruebas hasta incorporar Auth; no confundir identidad local con cuenta autenticada. |
| `FiltroIA` aprueba siempre; Admin/Chat/Perfil tienen simulaciones | No convertirlas en éxitos reales. Revisión local/manual de alcance limitado; chat remoto, IA y edad quedan pendientes. |

### Correspondencia con la interfaz

| Pantalla | REST | SDK posterior | Datos propios |
|---|---|---|---|
| Crear Lobby | Geoapify búsqueda/mapa, Calendarific aviso debajo de fecha | Maps Compose opcional | Formulario y lobby real |
| Detalle | Geoapify mapa, Open-Meteo tarjeta después de ubicación | Maps Compose opcional | Cupos, participantes y acción contextual |
| Explorar | Ninguna consulta adicional obligatoria | Fused Location para radios 2/5/10 km | Lobbies públicos activos según reglas |
| Mis Lobbies | — | Firestore | Creados y participaciones del usuario |
| Check-in | QR Server, imagen de prueba no sensible | Fused Location solo proximidad voluntaria | Participación y estado de asistencia; no confirmar sin validación real |
| Perfil / login nuevo | — | Firebase Authentication | Perfil y sesión |
| Moderación / Admin | IA futura, no incluida | Firestore futuro para reportes | Pendiente/aprobado/bloqueado, revisión autorizada |
| Chat | — | Firestore futuro | Fuera del alcance mínimo; no simular envío en normal |

**Criterio:** Geoapify, Open-Meteo, Calendarific, QR Server y Room constituyen la entrega académica prioritaria. Firebase, Maps y Fused Location complementan, no sustituyen, REST. Fused Location es especialmente útil para radios y proximidad, aunque no es requisito para terminar REST. No añadir verificación de edad ni IA real en esta etapa. No se exige que toda pantalla sea multiusuario antes de completar los SDK; marcar explícitamente los flujos pendientes.

## 1. Arquitectura de referencia

Pokédex separa favoritos (datos permanentes del usuario) y `pokemon_cache` (datos descargados) en `pokedex.db`, con DAO independientes, repositorios, Flow, escrituras suspend, Singleton y migraciones. Curio organiza una base Room por API (`MlpDatabase`, `CatDatabase`, `JokesDatabase`, `ExtinctAnimalsDatabase`), con Entities, DAO, caché, favoritos, estado de sincronización según necesidad, mappers y repositorios. En Curio, un RetrofitClient compartido crea instancias para distintas URLs base; CatRepository conserva la caché ante errores y CatCacheDao reemplaza los datos y registra la sincronización de forma transaccional.

VamosPues combinará la separación de bases de Curio con la distinción de datos propios y caché de Pokédex. Room será la fuente local de verdad. Los datos remotos se validan y transforman antes de escribirlos; la UI observa Room y no Retrofit directamente.

```mermaid
flowchart TD
  V[Compose View] --> VM[ViewModel / UiState]
  VM --> R[Repository]
  R --> S[ApiService / Retrofit / DTO]
  S --> API[REST API]
  R --> D[DAO / Entity / Room]
  D --> R
  R --> VM
  VM --> V
```

### Bases propuestas

| Base | Tablas principales | Uso | Responsable |
|---|---|---|---|
| location.db | location_cache, location_cache_state | Caché de búsquedas | A |
| weather.db | weather_cache | Caché meteorológica | B |
| calendar.db | holidays, holiday_cache_state | Caché de feriados y sincronización | C |
| vamospues.db | usuarios, categorias, lobbies, participaciones | Persistencia permanente del dominio | D (C puede colaborar) |
| Firestore | Colecciones de lobbies | Persistencia remota complementaria | D |

Tres bases de caché externas independientes y una base principal relacional reducen conflictos durante el trabajo paralelo. Las tablas del dominio comparten `vamospues.db` para permitir claves foráneas y transacciones. No existen claves foráneas entre archivos SQLite distintos; guardar las coordenadas seleccionadas en el lobby, independientemente de la caché de Geoapify, solo cuando los términos del proveedor permitan ese almacenamiento. Si no lo permiten, ofrecer entrada manual autorizada y no persistir datos sujetos a esa restricción.

### Esquema principal mínimo (contrato a confirmar en P-00)

| Tabla | Claves y campos mínimos |
|---|---|
| usuarios | id String PK, nombre, email, reputacionKarma, estadoCuenta; sin contraseñas/tokens |
| categorias | id String PK, nombre, requiereVerificacionEdad |
| lobbies | id String PK, organizadorId FK, categoriaId FK, titulo, descripcion, fechaHora, cupoMaximo, tipoAcceso, visibilidad, nivel, estado, codigoInvitacion cuando corresponda, nombreLugar, direccion, referencia, latitud, longitud |
| participaciones | PK compuesta lobbyId + usuarioId, ambas FK; fechaUnion, estado, checkInRealizado |

```mermaid
erDiagram
  USUARIOS ||--o{ LOBBIES : organiza
  CATEGORIAS ||--o{ LOBBIES : clasifica
  USUARIOS ||--o{ PARTICIPACIONES : participa
  LOBBIES ||--o{ PARTICIPACIONES : contiene
```

Indexar FKs y consultas relevantes; definir explícitamente políticas de borrado. No borrar usuarios o categorías si deja referencias inválidas. Eliminar un lobby propio y sus relaciones solo mediante operación autorizada y transaccional. No duplicar el contador de cupos: derivarlo de participaciones confirmadas. La moderación mínima requiere estado persistido; historial de análisis y reportes pueden añadirse con una migración posterior si quedan fuera del alcance. Definir representación estable para enums y State, y para LocalDateTime (hora local del evento, zona documentada; Bolivia inicialmente America/La_Paz). No usar ordinal de enum como contrato persistente.

### Contratos para trabajar sin depender de otras ramas

- A entrega `Ubicacion` existente, incluyendo coordenadas válidas y referencia editable. B recibe coordenadas y fecha/hora como parámetros, no importa código aún inexistente de A/D. C entrega un `HolidayNotice` que recibe fecha. D entrega contratos de creación, consulta por ID y participación mediante Repository/ViewModel; A no modifica ese ViewModel.
- P-00 debe publicar un documento de firmas y responsabilidades en `docs/CONTRATOS_INTEGRACION.md`. Si se acuerdan interfaces compartidas compilables, crearlas una sola vez; no añadir stubs que afirmen éxito. Todos usan fixtures/inyección de dependencias hasta integrar.
- D es dueño de la base principal y el dominio de lobbies/participaciones. C puede colaborar en usuarios y categorías dentro de una tarea coordinada, sin editar simultáneamente Database, migraciones o esquemas. B es dueño del componente de clima; la conexión real de DetalleGraph se reserva a integración.
- Definir identidad local explícita para la etapa Room y pruebas, sin afirmar autenticación real. Modo normal local no obtiene identidad de `FakeData.usuarioActual`; el inicio de sesión real llega en P-17/P-19.

### Estructura objetivo

```text
com.example.vamospues/
├── data/
│   ├── FakeData.kt
│   ├── remote/
│   │   ├── RetrofitClient.kt
│   │   ├── location/  (Service, DTOs, RemoteDataSource)
│   │   ├── weather/   (Service, DTOs, RemoteDataSource)
│   │   ├── calendar/  (Service, DTOs, RemoteDataSource)
│   │   ├── qr/        (Service, RemoteDataSource)
│   │   ├── auth/
│   │   └── firestore/
│   ├── local/
│   │   ├── location/  (LocationCacheEntity, LocationCacheStateEntity, LocationCacheDao, LocationDatabase)
│   │   ├── weather/   (WeatherCacheEntity, WeatherCacheDao, WeatherDatabase)
│   │   ├── calendar/  (HolidayEntity, HolidayCacheStateEntity, HolidayDao, CalendarDatabase)
│   │   └── lobby/     (UsuarioEntity, CategoriaEntity, LobbyEntity, ParticipacionEntity, DAO, VamosPuesDatabase)
│   ├── mappers/       (LocationMappers, WeatherMappers, CalendarMappers, LobbyMappers)
│   ├── LocationRepository.kt
│   ├── WeatherRepository.kt
│   ├── CalendarRepository.kt
│   ├── QrRepository.kt
│   ├── LobbyRepository.kt
│   └── AuthRepository.kt
├── model/             (modelos existentes, Pronostico, Feriado)
├── ui/
│   ├── components/
│   ├── navigation/
│   ├── screens/       (ViewModels y UiStates por funcionalidad)
│   └── theme/
├── util/Resultado.kt
└── MainActivity.kt
```

Adaptar nombres al código existente; no crear archivos vacíos para cumplir el árbol.

## 2. Distribución y fases

| Persona | REST | Room | SDK posterior | Rama inicial |
|---|---|---|---|---|
| A | Geoapify | LocationDatabase | Google Maps Compose | feature/location |
| B | Open-Meteo | WeatherDatabase | Fused Location Provider | feature/weather |
| C | Calendarific | CalendarDatabase | Firebase Auth | feature/calendar |
| D | QR Server | VamosPuesDatabase | Cloud Firestore | feature/qr-lobbies |

1. P-00: base común, A; integrar antes de crear las cuatro ramas.
2. P-01 a P-12: REST, persistencia y MVVM en paralelo, en orden dentro de cada rama.
3. P-13: integrar los cuatro PR y verificar REST + Room.
4. P-14: preparación SDK por un solo responsable.
5. P-15 a P-18: SDK en paralelo con contratos acordados.
6. P-19: integración SDK, auditoría y release.

### Propiedad de archivos compartidos

| Archivo/componente | Responsable |
|---|---|
| Gradle, catálogo, Manifest, RetrofitClient, Resultado | A en P-00; un responsable en P-14 |
| Ubicacion.kt y CrearLobbyScreen.kt, UbicacionBlock.kt | A (coordinar contrato con B y D; distancia en P-00 o cambio acordado) |
| DetalleLobbyScreen.kt | B |
| HolidayNotice y demás componentes de feriados | C |
| Lobby.kt, Usuario.kt, Participacion.kt, base principal, CheckInScreen, MisLobbiesScreen, ExplorarScreen | D en REST; B recibe Explorar en P-16 después de integrar |
| NavGraph, Rutas, Graphs compartidos, Config.kt | Responsable de integración; Config y contratos iniciales en P-00 |
| Base de datos de cada funcionalidad | Su responsable |

C no modifica CrearLobbyScreen; D implementa el contrato para guardar lobbies sin editar esa pantalla; A no modifica DetalleLobbyScreen; los componentes se conectan en P-13. Los cambios de contratos imprescindibles se acuerdan antes de trabajar.

### Git: preparación

Identificar primero la rama que contiene la remodelación visual más reciente. Integrar los PR visuales necesarios o acordar una base común que los preserve. No empezar desde pantallas obsoletas. Comprobar árbol limpio.

```powershell
git switch develop
git pull --ff-only origin develop
git status
# Solo A:
git switch -c feature/api-base
```

## 3. Contexto general para los cuatro agentes

Copiar este bloque al inicio de cada conversación con el agente.

```text
Trabajaremos sobre VamosPues (FSAguilar/ProyectoProgra3-Grupo2), Kotlin y Jetpack Compose. Conserva la remodelación Figma, componentes, tema, AuroraBackground único, navegación, validaciones y selectores nativos de fecha y hora.

No tienes acceso a Practica-APIs ni PokeApiEjemplo. Reproduce estas características explícitas de los proyectos de referencia:
- MVVM: Compose -> ViewModel/UiState -> Repository -> fuentes remota y local. StateFlow, viewModelScope, Coroutines. La UI no llama Retrofit ni DAO.
- Retrofit, OkHttp y Gson: un RetrofitClient compartido que crea instancias por URL base. ApiService con anotaciones HTTP y funciones suspend. DTOs según JSON real, @SerializedName cuando corresponda. Mappers de extensión DTO/modelo/Entity. Modelos de dominio independientes de Gson, Room y Firebase.
- Curio: base Room independiente por funcionalidad, Entities y DAO propios, Singleton thread-safe con @Volatile, synchronized, Room.databaseBuilder y applicationContext. Pokédex: separar información permanente de usuario de caché remota reconstruible.
- Room: nuevas bases version=1, exportSchema=true, nombres de archivo distintos, esquemas en app/schemas. DAO con Flow para observación y suspend para operaciones puntuales. Migraciones explícitas si cambia un esquema publicado. Sin fallbackToDestructiveMigration ni allowMainThreadQueries.
- Repository: inyección por constructor de DAO y API/fuente remota; observar Room mediante Flow y transformar Entities a modelos; actualizar desde la API, validar y mapear antes de guardar; reemplazo transaccional cuando corresponda. Mantener caché válida al fallar la red, distinguir vacío, error y datos desactualizados. Claves de caché incluyen parámetros relevantes. Nunca eliminar lobbies propios al limpiar cachés externas.
- Utilizar Resultado.Exito(datos) y Resultado.Error(mensaje). Manejar IOException, HttpException y errores de transformación; relanzar CancellationException.
- No guardar claves privadas, contraseñas o tokens en código, Room o Logcat. Usar configuración local excluida de Git. BuildConfig no protege secretos frente a inspección del APK. Probar con datos ficticios y servicios autorizados.
- Trabajar solo sobre archivos asignados. No modificar Gradle, Manifest, RetrofitClient, navegación o modelos compartidos sin coordinación. No duplicar utilidades. No eliminar FakeData.kt mientras tenga consumidores.
- Inspeccionar código y git status antes de cada tarea. Implementar, compilar, ejecutar pruebas disponibles y resumir archivos creados/modificados, decisiones, pruebas, pendientes y dependencias. No afirmar que algo fue probado si solo existe código. No hacer commits, push, merge ni cambiar ramas automáticamente.
- Base analizada develop: 5ff02d5. Inspecciona cambios actuales antes de tocar código. Config.MODO_DEMO existe y vale true. No crear otro sistema paralelo: usar una política central de demo explícito solo debug y previews, por defecto desactivado; release siempre sin selector. FakeData, fechas forzadas, distancias fijas, formularios precargados y callbacks simulados deben quedar aislados en demo. El selector nunca escribe en Room ni activa operaciones reales. No confundir ocultar un selector con implementar la lógica.
- En normal, los botones, chips y acciones de estado se conservan pero derivan de datos y reglas reales. Reutiliza accionPorDefecto de DetalleUiState, revisando elegibilidad, visibilidad, invitación, cupos, estado de cuenta, fecha y participación. No autorizar por UI. Mantén los filtros normales de categoría/radio, no son selectores demo.
- Persistencia principal: usuarios, categorias, lobbies y participaciones en una sola VamosPuesDatabase; relación organizador/categoría y PK compuesta lobbyId/usuarioId. Restaurar estado y relaciones con una fábrica controlada de rehidratación; no invocar crearLobby, unirse, confirmar o transiciones como efectos secundarios de lectura. Comandos reales con transacciones y pruebas.
- No mostrar como funcional lo que no se implementó: chat, reportes remotos, verificación de edad, moderación IA y asistencia real pueden quedar no disponibles con mensaje explícito. No aprobar automáticamente por el FiltroIA simulado. No compartir ubicaciones privadas con proveedores ni revelar detalles de lobbies privados a usuarios no autorizados.
Espera el siguiente prompt específico.
```

## 4. Fase 0 — P-00: base compartida (A)

```text
Implementa P-00, configuración base REST y Room. Inspecciona AGP, Kotlin, Gradle y catálogo de versiones; añade versiones compatibles de Retrofit, Gson Converter, OkHttp, Room Runtime, Room KTX, Room Compiler con KSP, Lifecycle ViewModel Compose, Lifecycle Runtime Compose, Coroutines, MockWebServer y Room Testing. Conserva dependencias existentes. Si AGP usa Kotlin integrado, no añadas directorios generados KSP mediante kotlin.sourceSets. Configura exportación de esquemas app/schemas.
Añade INTERNET al Manifest si falta; no solicites ubicación todavía.
Crea data/remote/RetrofitClient.kt con un OkHttpClient compartido y fun crear(baseUrl: String): Retrofit usando GsonConverterFactory. Cada módulo creará su propio Service llamando RetrofitClient.crear(BASE_URL).create(Service::class.java); no referencies clases que aún no existen. No registres URLs con claves o tokens.
Crea util/Resultado.kt si falta: sealed class Resultado<out T>, Exito<T>(datos: T), Error(mensaje: String): Resultado<Nothing>.
Configura GEOAPIFY_API_KEY y CALENDARIFIC_API_KEY mediante local.properties o equivalente, excluido de Git, y BuildConfig si es compatible. Permite compilar sin claves; los futuros repositorios manejarán ausencia de clave. No incluyas claves reales.
Inspecciona Ubicacion.kt, Lobby.kt, Usuario.kt, Participacion.kt, Categoria.kt, Config.kt, DetalleUiState.kt, Rutas.kt y Graphs. Publica docs/CONTRATOS_INTEGRACION.md con firmas, propiedad de archivos, IDs String, coordenadas, zona/fecha y hora, identidad local, modelo de solicitud de creación, lectura por ID y eventos de participación. Acuerda con A/B/C/D sin rediseñar el dominio. Define las cuatro tablas de VamosPuesDatabase y restauración controlada; no implementes aún sus Entities. Define contratos de componentes y callbacks para que compilen por separado o usen fixtures.
Centraliza la política existente Config.MODO_DEMO: debug opt-in y previews, normal por defecto y release siempre false. Revisa configuración de BuildConfig; no cambies simultáneamente pantallas. Implementa o acuerda con A el cálculo puro de distancia geográfica en metros de Ubicacion (Haversine o API Android apropiada, tests de igualdad/simetría/distancia conocida). Define origen de referencia manual público para pruebas y ausencia de origen en normal; nunca usar coordenadas ficticias sin etiqueta.
No implementes APIs concretas, bases ni pantallas. Ejecuta assembleDebug y pruebas existentes. Entrega firmas exactas de funciones y configuración para el equipo.
```

```powershell
git status
git diff
git add .
git commit -m "build: configurar Retrofit y Room para integraciones"
git push -u origin feature/api-base
```

PR `feature/api-base` → `develop`. Tras aprobar e integrar, todos ejecutan `git switch develop` y `git pull --ff-only origin develop`; cada integrante crea únicamente su rama asignada.

## 5. Persona A — Geoapify

```powershell
git switch -c feature/location
```

Documentación: [Geoapify](https://apidocs.geoapify.com/docs/), [Static Maps](https://apidocs.geoapify.com/docs/maps/static/).

### P-01 — Capa remota

```text
Implementa P-01: Geoapify REST usando la base P-00.
Base URL https://api.geoapify.com/. GET v1/geocode/search con text, filter=countrycode:bo, format=json, limit=5, apiKey. Implementa GET v1/geocode/autocomplete según documentación. Complementariamente prepara GET v1/staticmap con centro, zoom, dimensiones, estilo y marcador documentados; devuelve imagen, no JSON.
Crea data/remote/location/LocationApiService.kt, LocationDtos.kt, LocationRemoteDataSource.kt y data/mappers/LocationMappers.kt. Usa RetrofitClient.crear, no dupliques cliente.
DTO contenedor results y DTO con place_id, formatted, name opcional, city, state, country, lat y lon. Comprueba nulabilidad y nombres reales; usa @SerializedName. Mapea a Ubicacion existente; si se requiere, crea LocationSearchResult. Descarta coordenadas inválidas; no anotes dominio con Room/Gson.
Prueba búsqueda de lugar público en Bolivia, respuesta vacía, opcionales ausentes, HTTP error, clave ausente/inválida mediante MockWebServer y fixtures. No implementes Room ni pantallas aún. Compila y resume.
```

Commit: `feat(location): implementar servicio REST de Geoapify`.

### P-02 — Persistencia de ubicaciones

| Columna de location_cache | Tipo |
|---|---|
| queryKey, placeId | String, PK compuesta |
| formatted | String |
| name, city | String? |
| latitude, longitude | Double |
| position | Int |
| cachedAt | Long |

```text
Implementa P-02: caché Room de Geoapify.
Crea LocationCacheEntity.kt, tabla location_cache, con primaryKeys=["queryKey","placeId"], formatted, name?, city?, latitude, longitude, position y cachedAt. Normaliza queryKey con texto, país, límite y tipo de búsqueda/autocompletado.
LocationCacheDao.kt: observarResultados(queryKey): Flow<List<LocationCacheEntity>>, obtenerResultados(queryKey), insertarTodos, eliminarPorConsulta y eliminarCaducados; suspend salvo Flow. reemplazarResultados con @Transaction, eliminar solo la consulta correspondiente. Crea LocationCacheStateEntity (location_cache_state), queryKey PK, cachedAt y fullySynced; registra consulta exitosa incluso vacía. Actualiza filas y metadata en la misma transacción y elimina metadata caducada junto con filas. Incluye ambas Entities en LocationDatabase.
LocationDatabase.kt: location.db, version=1, exportSchema=true, Singleton thread-safe, applicationContext, locationCacheDao(). Sin migración destructiva.
Amplía LocationMappers para Entity <-> modelo. Crea data/LocationRepository.kt con DAO y fuente remota inyectados; observarUbicaciones(query), actualizarUbicaciones(query,forceRefresh): Resultado, obtenerMapaEstatico si procede. Room emite primero; refresca de forma controlada. Vigencia propuesta 24 h solo si las condiciones del proveedor lo permiten. Conserva atribución. Si falla red, conserva datos locales permitidos. No metas imágenes en Room; caché de archivos solo si está permitida.
Prueba Room en memoria: inserción, Flow, reemplazo transaccional, separación de consultas, duplicados y conservación ante fallo remoto. Compila y resume.
```

Commit: `feat(location): añadir persistencia Room de ubicaciones`.

### P-03 — MVVM y UI

```text
Implementa P-03: LocationViewModel y LocationUiState, con texto, resultados, carga, error, ubicación seleccionada y datos locales/desactualizados. Observa Repository con StateFlow y viewModelScope. Debounce ~400 ms, longitud mínima de búsqueda, cancelar/ignorar consultas antiguas.
Crea LocationSearchContent y conecta en CrearLobbyScreen.kt en la sección existente Ubicación (placeholder de 140 dp, Nombre del lugar, Dirección y Referencia). En normal no rellenes datos de Lima ni coordenadas ficticias; permite elegir lugar público y conservar referencia editable. Si se cambia manualmente el nombre/dirección, invalida la selección anterior hasta confirmar coordenadas coherentes. No publiques ubicación privada a servicios externos. Conserva selectores nativos de fecha y hora, validaciones, Figma y AuroraBackground. Selección entrega Ubicacion al flujo de creación mediante contrato P-00, sin depender de LobbyRepository aún.
Crea StaticLocationMap reutilizable si está disponible y prepara UbicacionBlock.kt para recibir mapa y callback de Cómo llegar, conservando el diseño. Comunica firmas a B/integrador. El Intent se conecta en P-13; no edites DetalleLobbyScreen ni Graphs compartidos. No implementes Google Maps ni modifiques LobbyRepository.
Verifica búsqueda, selección y recuperación offline. Compila y resume.
```

Commit: `feat(location): integrar búsqueda de ubicación con MVVM`.

```powershell
git push -u origin feature/location
```

## 6. Persona B — Open-Meteo

```powershell
git switch -c feature/weather
```

Documentación: [Forecast API](https://open-meteo.com/en/docs).

### P-04 — Capa remota

```text
Implementa P-04: Open-Meteo REST. Base URL https://api.open-meteo.com/. GET v1/forecast con latitude, longitude, hourly=temperature_2m,precipitation_probability,weather_code,wind_speed_10m, timezone=America/La_Paz, forecast_days=7. Servicio público no comercial sin API Key.
Crea WeatherApiService.kt, WeatherDtos.kt, WeatherRemoteDataSource.kt bajo data/remote/weather/, WeatherMappers.kt y model/Pronostico.kt. Usa RetrofitClient.crear.
DTO: latitude, longitude, timezone, hourly_units, hourly; hourly contiene arreglos paralelos time, temperature_2m, precipitation_probability, weather_code, wind_speed_10m. Respeta nulabilidad y valida tamaños. Mapea a lista de Pronostico por hora con fecha/hora, coordenadas, temperatura, probabilidad de precipitación, código y viento. Documenta unidades y traduce códigos a descripciones/iconos apropiados.
Recibe lat/lon por parámetros; usa coordenadas públicas de prueba sin depender de A. No modifiques Ubicacion.kt. No confundas clima actual y pronóstico del evento. Prueba JSON correcto, valores ausentes, arreglos incompatibles y HTTP error. Sin Room ni UI aún. Compila y resume.
```

Commit: `feat(weather): implementar servicio REST de Open-Meteo`.

### P-05 — Caché meteorológica

| Columna de weather_cache | Tipo |
|---|---|
| locationKey, forecastTime | String, PK compuesta |
| latitude, longitude | Double |
| temperature, windSpeed | Double? |
| precipitationProbability, weatherCode | Int? |
| cachedAt | Long |

```text
Implementa P-05: Room offline-first para clima. WeatherCacheEntity.kt, tabla weather_cache, PK compuesta locationKey y forecastTime; añade coordenadas, temperatura, probabilidad de precipitación, código, viento y cachedAt. Normaliza locationKey y documenta la interpretación de zona horaria de forecastTime.
WeatherCacheDao: observarPronosticos(locationKey): Flow<List<WeatherCacheEntity>>, obtenerPronosticos, insertarTodos, eliminarPorUbicacion, eliminarCaducados. reemplazarPronosticos con @Transaction, sin borrar otras ubicaciones.
WeatherDatabase: weather.db, version=1, exportSchema=true, Singleton thread-safe, weatherCacheDao(). Amplía WeatherMappers entre Entity y Pronostico.
WeatherRepository con DAO y fuente remota inyectados: observarPronosticos(lat,lon), actualizarPronosticos(lat,lon,forceRefresh). Vigencia 60 minutos configurable, reloj inyectable. UI observa Room. Selecciona la hora del lobby; si está fuera del rango, indica que no hay pronóstico. Si falla red, conserva caché válida e indica antigüedad; nunca presentes datos viejos como actuales.
Prueba inserción, separación de ubicaciones, reemplazo transaccional, caducidad, fallo remoto y fechas fuera de rango. Compila y resume.
```

Commit: `feat(weather): añadir caché meteorológica con Room`.

### P-06 — MVVM y UI

```text
Implementa P-06: WeatherViewModel y WeatherUiState. Recibe lat/lon y fecha/hora de actividad por parámetros, observa WeatherRepository mediante StateFlow. Gestiona carga, datos disponibles, error, caché/desactualización y pronóstico fuera de rango.
Crea WeatherCard reutilizable con temperatura, descripción, probabilidad de lluvia, viento y actualización. Prepara un slot opcional para WeatherCard después de UbicacionBlock en DetalleLobbyScreen.kt, sin importar clases todavía inexistentes de A/D. Conserva Figma, claro/oscuro y fondos. El DetalleLobbyUi actual no incluye coordenadas ni fecha estructurada; acuerda un contrato de datos (no extraer fecha del resumen formateado), que el integrador alimentará desde LobbyRepository en P-13. Usa coordenadas reales autorizadas y fecha/hora del evento; no inventes pronóstico ni envíes ubicaciones privadas a terceros. Coordina contrato con A y D. No modifiques CrearLobbyScreen ni LobbyRepository.
Comprueba online y offline. Compila y resume.
```

Commit: `feat(weather): mostrar pronóstico en detalle de lobby`.

```powershell
git push -u origin feature/weather
```

## 7. Persona C — Calendarific

```powershell
git switch -c feature/calendar
```

Documentación: [Calendarific](https://calendarific.com/api-documentation). Según la revisión previa, la conservación de datos está limitada a 30 días; verificar las condiciones vigentes antes de activar caché.

### P-07 — Capa remota

```text
Implementa P-07: Calendarific REST. Base URL https://calendarific.com/api/v2/. GET holidays con api_key configurada localmente, country=BO y year seleccionado. Conserva categorías: no clasifiques todos como feriados nacionales.
Crea CalendarApiService.kt, CalendarDtos.kt, CalendarRemoteDataSource.kt en data/remote/calendar/, CalendarMappers.kt y model/Feriado.kt. Usa RetrofitClient.crear.
DTO: meta, response.holidays; cada feriado puede contener name, description, date.iso, date.datetime, type, primary_type, country. Verifica nombres y nulabilidad reales, @SerializedName si corresponde. Modelo Feriado: nombre, fecha ISO yyyy-MM-dd, descripción opcional, país, categorías, año. Usa sistema de fechas compatible. Conserva múltiples feriados de una fecha.
Prueba año actual en Bolivia, clave inválida, respuesta vacía, error HTTP y campos opcionales faltantes. No modifiques selectores ni Room/UI todavía. Compila y resume.
```

Commit: `feat(calendar): implementar servicio REST de Calendarific`.

### P-08 — Persistencia de feriados

| Tabla | Campos |
|---|---|
| holidays | id (PK), country, year, date, name, description, categories |
| holiday_cache_state | country + year (PK), cachedAt, fullySynced |

```text
Implementa P-08: caché Room de Calendarific. HolidayEntity.kt para holidays: id estable que distinga feriados de igual fecha, country, year, date, name, description?, categories persistibles. HolidayCacheStateEntity.kt: tabla holiday_cache_state, PK compuesta country/year, cachedAt, fullySynced. Distingue una consulta exitosa vacía de una inexistente. Usa TypeConverters solo si necesarios.
HolidayDao.kt: observarFeriados(country,year), observarPorFecha(country,date) mediante Flow, obtenerEstado, insertarTodos, eliminarPorAnio, guardarEstado. @Transaction para reemplazarFeriados y actualizar estado conjuntamente. Limpieza transaccional de datos y estados caducados.
CalendarDatabase.kt: calendar.db, ambas Entities, version=1, exportSchema=true, Singleton, holidayDao(). Crea CalendarRepository.kt con DAO y fuente remota inyectados; observarFeriados, observarFeriadosPorFecha, actualizarFeriados(country,year,forceRefresh). Mappers Entity <-> modelo.
Vigencia de actualización propuesta 7 días; verificar términos y respetar el máximo de conservación autorizado (30 días según revisión previa). Elimina los datos caducados y no los muestres, incluso offline. Ejecuta limpieza al abrir y consultar; documenta límites cuando la app no se ejecuta y adopta una estrategia compatible con los términos. Si no es posible cumplirlos, no habilites caché persistente del proveedor. En error, conserva solo caché permitida.
Prueba persistencia, consulta por fecha, años diferentes, duplicados, reemplazo transaccional, respuesta vacía, caducidad mediante reloj de prueba. Compila y resume.
```

Commit: `feat(calendar): persistir feriados y estado de caché en Room`.

### P-09 — MVVM y componente

```text
Implementa P-09: CalendarViewModel.kt y CalendarUiState.kt. Recibe fecha seleccionada, observa Repository, gestiona StateFlow, carga, error y datos locales.
Crea HolidayNotice.kt reutilizable, que muestre nombre y categoría de feriados coincidentes debajo del selector de fecha existente; recibe LocalDate según contrato P-00. No impidas crear un lobby por ser feriado. Respeta Figma, tema claro/oscuro y selectores nativos de fecha/hora. No edites CrearLobbyScreen.kt (A); documenta firma del componente y conexión con fecha. Previews ficticias y pruebas de estado. Compila y resume.
```

Commit: `feat(calendar): añadir aviso de feriados mediante MVVM`.

```powershell
git push -u origin feature/calendar
```

## 8. Persona D — QR Server y persistencia de lobbies

```powershell
git switch -c feature/qr-lobbies
```

Documentación: [QR Server](https://goqr.me/api/doc/create-qr-code/). Devuelve una imagen, por lo que no necesita DTOs JSON artificiales.

### P-10 — Capa remota QR

```text
Implementa P-10: QR Server REST. Base URL https://api.qrserver.com/v1/. GET create-qr-code/ con size=250x250, data=identificador público o ficticio de demostración, format=png. Usa Retrofit y okhttp3.ResponseBody; reutiliza RetrofitClient.
Crea data/remote/qr/QrApiService.kt, QrRemoteDataSource.kt y data/QrRepository.kt. Operación suspend para generar QR; maneja HTTP, respuesta vacía, errores de conexión; cierra ResponseBody y mueve archivos/decodificación fuera del hilo principal cuando corresponda. No guardes bitmaps grandes en Room; caché opcional de archivos.
No envíes tokens, contraseñas, coordenadas privadas, códigos reales de invitación ni credenciales de check-in al proveedor. El QR es una demostración, no una verificación real de asistencia.
Prueba PNG válido, HTTP error, respuesta inválida y fallo de red. No modifiques otras APIs ni bases. Compila y resume.
```

Commit: `feat(qr): implementar generación QR mediante REST`.

### P-11 — Persistencia relacional del dominio

La base principal ya no será una tabla aislada de lobbies. Implementar `VamosPuesDatabase` (`vamospues.db`) con las cuatro tablas de la sección 1. La relación entre usuarios, categorías, lobbies y participaciones es obligatoria para restaurar cupos, solicitudes y asistencia registrada. D puede delegar Entities/DAO de usuarios y categorías a C con un contrato congelado, manteniendo un solo propietario de Database y esquema.

```text
Implementa P-11: persistencia permanente del dominio, independiente de las cachés. Inspecciona modelos actuales, clases State, enum y contratos de P-00. Lobby inicia en PendienteModeracion y mantiene listas privadas; Participacion tiene referencia a Usuario y Lobby, y Usuario mantiene relaciones propias. No serialices el grafo con Gson ni sustituyas los modelos de dominio.
Crea data/local/lobby/ con UsuarioEntity, CategoriaEntity, LobbyEntity y ParticipacionEntity y sus DAO. Usa las tablas usuarios, categorias, lobbies, participaciones del contrato. IDs String estables, organizadorId y categoriaId FKs indexadas; participaciones PK compuesta lobbyId/usuarioId con FKs indexadas, fechaUnion, estado y checkInRealizado. Conserva todos los campos relevantes de Lobby: nivel, visibilidad, acceso, código de invitación cuando corresponda, coordenadas y referencia. Persiste estado del lobby y de cuenta mediante códigos estables, no ordinales; fecha/hora con representación documentada. No guardar contraseñas/tokens. Protege datos privados. Define políticas explícitas de borrado e integridad; ninguna FK a otras bases. Los cupos se derivan de confirmados.
Crea VamosPuesDatabase.kt, vamospues.db, version=1 si nueva, exportSchema=true, Singleton thread-safe con applicationContext, DAO de las cuatro tablas. Sin fallbackToDestructiveMigration. Si ya existe una versión instalada/publicada, no cambiar nombre para perder datos: diseñar migración real y probarla.
DAO con Flow para observar usuarios, categorías, lobbies, relaciones y participaciones; suspend para CRUD y consultas puntuales. Usa @Transaction o withTransaction para cargar agregados coherentes y escribir operaciones que afectan varias tablas. Incluye consultas por ID, creados por usuario, participaciones de usuario y lobbies públicos según dominio. Evita lecturas N+1 cuando sea posible.
Mappers: implementa una fábrica interna/controlada de rehidratación o mecanismo equivalente que restaure estado, organizador, categoría y participaciones con referencias coherentes, sin llamar a crearLobby, agregarParticipante, confirmar ni cambiarEstado durante la lectura. Conserva estados terminales y checkInRealizado; no inventes datos ni reconstruyas todos como PendienteModeracion. Reutiliza IDs para comparar identidad; corrige el uso de identidad referencial (===) en realizarCheckIn cuando se hidratan instancias distintas. Si el dominio necesita cambios mínimos, coordina y prueba invariantes. No habilites confirmación real de asistencia aún.
LobbyRepository: observarLobbies, observarLobby(id), observarCreados(usuarioId), observarParticipaciones(usuarioId), crearLobby, actualizarLobby, eliminarLobby, unirse, solicitarParticipacion, aprobar/rechazar solicitud y revisarLobby (alcance local autorizado). Usa transacciones para elegibilidad, cupos, ausencia de duplicados, permisos del organizador y cambios de estado. Respeta visibilidad e invitación; no aceptar participantes en bloqueados/finalizados, ni permitir aprobar ajenos. Revisa transición Lleno/Activo y estados PENDIENTE/CONFIRMADA/RECHAZADA/CANCELADA. No autoaprobar lobbies mediante FiltroIA simulado. Los nuevos lobbies se guardan pendientes; solo una revisión local autorizada explícita puede activarlos. En la primera etapa la identidad/autoridad local es de prueba, no seguridad multiusuario.
Si se necesitan categorías iniciales, sembrarlas idempotentemente. Datos ficticios solo en demo/fixtures o si se importa explícitamente un conjunto de prueba; no reinsertar al abrir ni usar FakeData como fallback normal. Coordina identidad local con contrato P-00. Nunca borrar dominio al limpiar cachés. Sin Firestore aún.
Pruebas: CRUD, integridad referencial, Flow, round-trip de estados incluyendo terminales, participaciones pendientes/confirmadas/rechazadas, reconstrucción sin efectos secundarios, cupos antes/después de reinicio, doble inscripción, último cupo concurrente, acceso privado, cambios autorizados, persistencia al cerrar/reabrir y aislamiento de cachés. No modifiques pantallas aún. Compila y resume.
```

Commit: `feat(lobby): implementar persistencia local de lobbies`.

### P-12 — MVVM, lobbies y QR

```text
Implementa P-12: integra LobbyRepository y QrRepository con MVVM. Crea/adapta ViewModels de creación, Explorar, Mis Lobbies, Detalle y Check-in conforme al contrato P-00, con StateFlow, UiStates y viewModelScope. UI no accede directamente a DAO/Retrofit. No edites pantallas ni Graphs de otros responsables; entrega firmas/slots y previews aisladas.
Conecta MisLobbiesScreen.kt y ExplorarScreen.kt a datos persistidos; Graphs compartidos se conectan en P-13. Mis Lobbies distingue creados y participaciones, conserva tarjetas y pestañas. Explorar conserva categorías, radios y Figma: elimina 1,2/3,4 km predeterminados y participación simulada en normal. Si hay origen manual autorizado calcula distancia con Ubicacion.calcularDistanciaA; si no, indica distancia no disponible y no aplica un filtro engañoso. B conectará GPS en P-16. Fechas de tarjetas derivan de fecha real, no siempre Hoy.
Creación: implementa comando que recibe todos los campos reales del formulario (categoría, título, descripción, fecha/hora, cupo, nivel conforme al dominio, acceso/visibilidad, ubicación/referencia), valida y devuelve ID solo tras persistir. No edites CrearLobbyScreen (A) ni navegues desde Repository. Nuevo lobby pendiente de revisión. Proporciona método de revisión local autorizada y operaciones de detalle/participación; no usar estado mutable de UI como fuente de verdad.
Detalle: expón observarLobby(id) y acciones unirse/solicitar/reportar solo si realmente soportadas, con resultado real. Reutiliza accionPorDefecto y ajusta reglas de elegibilidad, estado y acceso; fecha/hora real para check-in. No escribas contadores directamente en la UI. Entrega contrato a B/integrador.
Check-in: sustituye CodigoQrDemo/MatrizQrDemo en el modo de demostración por imagen PNG generada por QR Server con payload no sensible; mantén tarjeta, estados de carga/error/reintento y renovación. En normal no simules escaneo, GPS ni ASISTENCIA_CONFIRMADA; si falta validación real, muestra función pendiente/no disponible. Temporizador de demo no equivale a expiración validada por servidor. No registrar asistencia solo por generar QR. CheckInScreen debe recibir contexto desde ViewModel, no consultar FakeData.
Conserva DemoEstadoSelector únicamente para demo explícito debug/previews, sin escribir en Room. Sustituye FakeData de las pantallas propias; no borres el archivo con consumidores. Prueba creación, solicitudes, cupos, reinicio, actualización/eliminación y QR de prueba. Compila y resume.
```

Commit: `feat(lobby): conectar persistencia y QR con la interfaz`.

```powershell
git push -u origin feature/qr-lobbies
```

## 9. Integración de REST y persistencia

Las fuentes remotas y locales se desarrollan sin depender de las otras ramas. Al integrar: B requiere coordenadas y fecha de lobby; C necesita fecha seleccionada; A y D acuerdan Ubicacion y persistencia; D entrega contrato de detalle por ID. Usar datos públicos de prueba mientras no estén disponibles las otras funcionalidades.

| Orden sugerido | PR hacia develop | Revisor |
|---|---|---|
| 1 | feature/location | B |
| 2 | feature/weather | A |
| 3 | feature/calendar | D |
| 4 | feature/qr-lobbies | C |

Antes de cada commit, revisar `git status` y `git diff`, añadir solo cambios de la tarea (o `git add .` si se comprobó todo), y usar el mensaje propuesto. Antes de aprobar PR, compilar y revisar pruebas. Actualizar cada rama si hace falta:

```powershell
git fetch origin
git merge origin/develop
```

Resolver conflictos preservando ambas funcionalidades. No usar push --force. Tras los cuatro PR:

```powershell
git switch develop
git pull --ff-only origin develop
git switch -c feature/integration-rest-room
```

### P-13 — Integración conjunta (un responsable)

```text
Implementa P-13 tras integrar los cuatro PR. Audita firmas reales, contratos y esquemas. No reimplementes módulos. Verifica RetrofitClient, cuatro REST, LocationDatabase (incluye metadata), WeatherDatabase, CalendarDatabase y VamosPuesDatabase con usuarios/categorias/lobbies/participaciones.
NavGraph y Graphs: conserva AuroraBackground único, navegación y diseño. Crea una composición/inyección compartida de repositorios y ViewModels según alcance de navegación, no instancias nuevas por recomposición. Conecta CrearLobbyGraph, ExplorarGraph, MisLobbiesGraph, DetalleGraph, CheckInGraph, ModeracionGraph y PerfilGraph donde corresponda. Usa collectAsStateWithLifecycle y estados reales. No usar FakeData.usuarioActual en normal; identidad local explícita de pruebas hasta Firebase.
Crear Lobby: integra búsqueda/selección de Geoapify en campos existentes y mapa estático, HolidayNotice debajo de fecha, callback con datos completos al ViewModel y validación de dominio. Formulario normal inicia vacío, sin dirección de Lima ni fechas ficticias. Conservar selectores nativos de fecha/hora y diseño. Navegar únicamente tras éxito de guardado y con ID real. Ajusta Rutas.MODERACION y ModeracionGraph para recibir lobbyId, observar estado real y abrir detalle con ese ID; editar recupera datos guardados. No aceptar un estado pasado por ruta como autoridad. Mantén pendientes hasta revisión local explícita autorizada; conectar AdminGraph al comando mínimo de aprobar/rechazar si viable, sin simular éxito. No publicar automáticamente al fallar moderación ni usar FiltroIA que aprueba siempre.
Explorar y Mis Lobbies observan Room, sin listas duplicadas. Mostrar públicos activos según reglas; pendientes aparecen en Mis Lobbies del organizador, no en Explorar. Filtros categoría y radio reales cuando exista origen; sin origen, desactivar radio/indicar que falta ubicación. Distancias y fechas no ficticias.
Detalle: observar agregado por ID y usuario actual; derivar accionPorDefecto con reglas revisadas, no usar unidoDemo ni mutar accion manualmente. Unirme/Solicitar ejecutan comandos transaccionales, actualizan cupos y solicitudes persistidas; aprobación/rechazo local autorizado y estado coherente tras reinicio. Preserva botones/chips, no los confundas con selectores demo. Integra WeatherCard después de UbicacionBlock con coordenadas y fecha estructurada autorizadas; mapa estático en slot existente. Cómo llegar abre app externa con Intent geo o alternativa compatible y manejo de ausencia de app, solo para destino que usuario puede conocer. No compartir ubicación privada sin permiso.
Check-in: usa lobby/participación persistidos y fecha real; imagen QR de prueba sin datos sensibles. Eliminar éxito simulado y validación GPS falsa del modo normal. Escaneo/verificación/registro real quedan pendientes si no existe mecanismo seguro. Chat, reportes, perfil y admin que aún no estén implementados deben indicar no disponible/pendiente y no afirmar operaciones exitosas. Mantener sus diseños y previews.
Config.MODO_DEMO: normal por defecto, release sin selector; solo activar demo explícitamente en debug/previews. Aislar fixtures y callbacks simulados de Room. Verificar todos los Graphs y pantallas, incluso las fuera de alcance: no usar fechas forzadas, acciones simuladas, identidad FakeData o datos de demo como si fueran reales. Mantener FakeData solo como fixture/demo donde corresponda.
Prueba extremo a extremo: buscar lugar público, seleccionar fecha/hora, feriado, crear lobby pendiente, ver Mis Lobbies, revisar con autoridad local de prueba, ver Explorar, abrir detalle y clima, unirse/solicitar con dos identidades locales de prueba, verificar cupos/estado tras reinicio, impedir duplicados y acceso no autorizado, generar QR demo sin confirmar asistencia, desconectar internet, conservar dominio y cachés permitidas. Verificar mapa/cómo llegar, claro/oscuro, modo normal y demo. Ejecuta assembleDebug, testDebugUnitTest, instrumentadas si hay dispositivo y compilación release si viable. Entrega evidencia, pruebas no ejecutadas y funciones pendientes. Sin SDK todavía.
```

```powershell
git add .
git commit -m "feat: integrar APIs REST y persistencia local"
git push -u origin feature/integration-rest-room
```

PR a develop. Este punto constituye la entrega académica prioritaria.

## 10. SDK complementarios — segunda etapa

| Persona | SDK | Rama |
|---|---|---|
| A | Google Maps Compose | feature/maps-sdk |
| B | Fused Location Provider | feature/device-location |
| C | Firebase Authentication | feature/firebase-auth |
| D | Cloud Firestore | feature/firestore |

### P-14 — Preparación SDK (un responsable)

```text
Implementa P-14: configuración común SDK. Inspecciona versiones y prepara dependencias compatibles Firebase BoM, Authentication, Firestore, Google Maps Compose, Google Play Services Location y Coroutines Play Services si corresponde. No dupliques dependencias.
Configura Google Services solo con configuración Firebase válida y autorizada. Configura clave de Maps sin secretos en Git. No actives facturación, ni crees servicios externos ni hagas operaciones comerciales. Mantén una variante local compilable sin servicios externos configurados. Documenta requisitos y configuraciones que debe proporcionar el equipo. No implementes funcionalidades aún. Compila y resume.
```

Integra esta base por PR antes de crear ramas SDK desde develop actualizado. Google Maps requiere configuración de facturación; si no está autorizada, conservar mapas estáticos. Los servicios Firebase necesitan un proyecto autorizado o emuladores.

### P-15 — A: Google Maps Compose

Documentación: [Maps Compose](https://developers.google.com/maps/documentation/android-sdk/maps-compose).

```text
Implementa P-15: Google Maps Compose para mostrar ubicaciones, sin reemplazar Geoapify REST. Crea LobbyMapContent.kt reutilizable que reciba Ubicacion o coordenadas. Mapa centrado, marcador, desplazamiento/zoom, estado de error/no disponible. Reutiliza el espacio de 140 dp en Crear Lobby y el bloque de ubicación del Detalle; conexión final en P-19. No reemplaces búsqueda Geoapify ni campos actuales.
No implementes Google Places o Directions, ni solicites permiso de ubicación para mostrar un marcador público. Conserva StaticLocationMap como alternativa si no hay Maps configurado. Respeta restricciones de API Key y facturación; no actives servicios de pago. No modifiques LocationDatabase. Mantén MVVM y Figma. Prueba con coordenadas públicas y compila.
```

Commit: `feat(maps): añadir mapa interactivo de lobbies`.

### P-16 — B: Fused Location Provider

Documentación: [Fused Location Provider](https://developers.google.com/location-context/fused-location-provider).

```text
Implementa P-16: fuente de datos del dispositivo y Repository que abstraigan Fused Location Provider. Solicita ubicación actual solo por acción voluntaria. Maneja permiso aproximado/preciso si necesario, permiso rechazado, ubicación desactivada/no disponible. Usa APIs modernas de permisos; coordina Manifest con responsable común.
No ubicación en segundo plano, seguimiento continuo, publicación automática ni almacenamiento de coordenadas personales por defecto. Crea componente reutilizable de utilizar mi ubicación; entrega coordenadas al ViewModel únicamente al solicitarlo. Integra filtros 2/5/10 km en ExplorarScreen/Explorar ViewModel (B es dueño en esta fase), reutiliza calcularDistanciaA en metros, elimina cualquier distancia fija restante; manejar permisos rechazados, precisión insuficiente, origen manual y sin origen. Geoapify sigue buscando lugares públicos. Prepara contrato de comprobación de proximidad voluntaria para Check-in (no confirmar asistencia por GPS solo; resultado insuficiente o no disponible cuando proceda). No edites CheckInGraph de D en paralelo, conectar en P-19. No modifiques WeatherDatabase ni LocationDatabase. Pruebas con ubicación simulada, radios límites y permisos; compila y resume.
```

Commit: `feat(location): integrar ubicación del dispositivo`.

### P-17 — C: Firebase Authentication

Documentación: [Firebase Auth Android](https://firebase.google.com/docs/auth/android/start).

```text
Implementa P-17: Firebase Authentication SDK con MVVM. Crea data/remote/auth/FirebaseAuthDataSource.kt, AuthRepository.kt, AuthMappers.kt, AuthViewModel.kt, AuthUiState.kt, LoginScreen.kt y RegisterScreen.kt según convenciones.
Implementa registro e inicio con correo/contraseña, observación de estado de autenticación, cierre de sesión, recuperación y verificación de correo si disponibles. Usa suspend/extensiones Coroutines apropiadas. Adapta FirebaseUser a Usuario sin depender de Firebase en dominio; distingue identidad y perfil. Usa UID estable y coordina UsuarioEntity con D; reemplaza identidad local solo tras autenticar, no mezcles cuentas ni migres automáticamente datos de demo. Prepara conexión de Perfil y login, cierre de sesión y estados de cuenta según autoridad remota; no confiar en selector admin. No asignar permisos administrativos desde cliente, ni almacenar contraseñas/tokens en Room. Sin SMS o servicios de pago.
Prueba con Firebase Emulator Suite o cuentas de prueba autorizadas. Documenta contrato para obtener UID autenticado, necesario para D. No modifiques navegación global simultáneamente con otros. Compila y resume.
```

Commit: `feat(auth): implementar autenticación mediante Firebase`.

### P-18 — D: Cloud Firestore

Documentación: [Firestore](https://firebase.google.com/docs/firestore).

Room continúa como fuente local observada por UI. Firestore es fuente remota compartida. La sincronización se coordina por LobbyRepository; evitar fuentes de verdad independientes.

```text
Implementa P-18: persistencia remota de lobbies mediante Firestore SDK. Conserva VamosPuesDatabase/LobbyRepository y las relaciones usuarios/categorias/lobbies/participaciones. Crea LobbyFirestoreDataSource.kt, representaciones de documentos, Mappers a dominio y Entity y sincronización coordinada por Repository. UI sigue observando Room.
Usa IDs estables, UID autenticado como organizador y escrituras idempotentes para evitar duplicados. Coordina contrato Auth con C; puedes usar identidad simulada en pruebas locales mientras termina C.
Alcance mínimo: crear lobby remoto autorizado, descargar lobbies visibles y perfiles mínimos autorizados, guardar agregados coherentes en Room, actualizar si autorizado, distinguir pendiente de sincronizar y sincronizado. Si se sincronizan participaciones, validar cupos, duplicados y permisos de forma atómica en servidor/transacciones y reglas; si no se completa, dejar participación remota deshabilitada, no simular. No permitir que cliente apruebe su propio lobby o se asigne rol admin. Añade columnas/tabla de sincronización mediante migración explícita si esquema publicado. No sobrescribir cambios locales pendientes con descargas. Define política de conflictos y espera confirmación remota antes de marcar éxito. Si edición/eliminación offline no puede resolverse correctamente, limítala a conexión y documenta. No presentes sincronización incompleta como completa.
Reglas de seguridad: impedir modificar lobbies ajenos, nada de lectura/escritura pública indiscriminada, no confiar solo en UI. No sincronizar perfiles privados innecesarios. Aislar datos locales por cuenta cuando corresponda y no mostrar información de una sesión anterior sin autorización.
Prueba Emulator Suite o proyecto autorizado: creación, sincronización, descarga a Room, duplicados, falta de red, escritura no autorizada, conservación de cambios pendientes. Compila y resume.
```

Commit: `feat(firestore): sincronizar lobbies con persistencia local`.

### P-19 — Integración SDK (un responsable)

```text
Implementa P-19 tras integrar PR de SDK. Conecta navegación de autenticación con estado de sesión; LobbyRepository con UID y sincronización remota. Integra mapa interactivo manteniendo Geoapify y mapa estático como alternativa; integra ubicación voluntaria del dispositivo.
Conecta filtros reales de Explorar con Fused Location y el contrato de proximidad de Check-in sin confirmar asistencia por GPS. Conecta Perfil con UID, elimina selector admin como autorización, separa datos por cuenta y conserva restricción de privacidad de lobbies. Verifica que Config.MODO_DEMO permanezca opt-in debug y que release nunca muestre selectores ni simulaciones de éxito. Conserva REST, Room, repositorios y Figma. Verifica funcionamiento local sin servicios complementarios configurados o sin conexión, sin omitir restricciones de acceso de cuentas. Verifica reglas Firestore contra operaciones no autorizadas. No actives servicios de pago. Compila, ejecuta pruebas disponibles y distingue funciones operativas, simuladas y pendientes de configuración.
```

## 11. Auditoría académica

```text
Audita VamosPues sin modificar archivos. Evalúa MVVM, Retrofit/OkHttp compartidos, Services, DTOs, Mappers, dominio, Repositories, Room, Entities, DAO, bases independientes, Singleton, esquemas/migraciones, Flow/StateFlow, Coroutines, persistencia permanente, offline-first, errores, credenciales y conservación de Figma.
Verifica que UI no llama Retrofit/DAO ni expone DTOs/Entities, que no hay migraciones destructivas, que limpiar cachés no borra lobbies, que errores preservan datos locales permitidos, que claves privadas no están en Git/Logcat, que Firestore bloquea operaciones no autorizadas, que Calendarific respeta límites de conservación y que no hay implementaciones duplicadas.
Comprueba específicamente las cuatro tablas de VamosPuesDatabase, FKs, transacciones de participación, restauración del State sin efectos secundarios, cupos tras reinicio, moderación por ID, no publicación de pendientes, datos privados, distancias reales, botón Cómo llegar, QR sin falsa asistencia y ausencia de FakeData/simulaciones en modo normal (incluidos Graphs y release). Diferencia estados reales y selectores demo. Ejecuta compilación y pruebas disponibles. Entrega tabla requisito/estado (correcto, parcial, incorrecto, no comprobado)/evidencia (archivo y ubicación)/problema/corrección sugerida. Prioriza problemas. No afirmar funcionamiento por mera existencia del código.
```

### Comandos de comprobación (PowerShell)

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:connectedDebugAndroidTest
```

La última requiere emulador o dispositivo. Registrar pruebas no ejecutadas como pendientes. Usar Android Studio → App Inspection → Database Inspector para verificar las tablas SQLite y demostrar persistencia real.

### Checklist

- [ ] P-00: base compartida integrada.
- [ ] A: P-01 Geoapify, P-02 Room, P-03 MVVM.
- [ ] B: P-04 Open-Meteo, P-05 Room, P-06 MVVM.
- [ ] C: P-07 Calendarific, P-08 Room, P-09 MVVM.
- [ ] D: P-10 QR, P-11 VamosPuesDatabase (4 tablas relacionadas), P-12 MVVM.
- [ ] P-13: integración REST/Room, pruebas unitarias, reinicio, offline, claro/oscuro.
- [ ] Crear guarda ID real; revisión local autorizada; pendientes no aparecen en Explorar.
- [ ] Participaciones/cupos/estados sobreviven reinicio, sin duplicados.
- [ ] Modo normal y release sin selectores ni éxitos simulados; demo no escribe en Room.
- [ ] Mapas, Cómo llegar, fechas reales y filtros de radio sin distancias inventadas.
- [ ] QR de prueba no confirma asistencia; funciones pendientes se identifican.
- [ ] P-14: base SDK.
- [ ] P-15 Maps, P-16 Location, P-17 Auth, P-18 Firestore.
- [ ] P-19: integración SDK y pruebas de seguridad.
- [ ] Auditoría final.
- [ ] Release.

## 12. Release

Propuesta, si no existen aún esos tags: v0.2.0 REST + Room y v0.3.0 SDK + persistencia remota. Verificar primero los tags. Actualizar versionName/versionCode antes de integrar el release correspondiente; aprobar PR develop → main.

```powershell
git fetch --tags
git tag --list
git switch main
git pull --ff-only origin main
# Solo si v0.2.0 está libre y el PR correspondiente ya fue integrado:
git tag -a v0.2.0 -m "APIs REST y persistencia local - VamosPues"
git push origin v0.2.0
```

## 13. Resultado esperado y prioridades

Flujo: identidad local explícita de prueba (Firebase en segunda etapa) → crear lobby (Geoapify, Calendarific) → guardar en Room como pendiente → revisión local autorizada → Explorar si aprobado y público → detalle (Open-Meteo, mapa estático o interactivo) → unirse/solicitar con persistencia → QR de demostración sin confirmar asistencia. Firestore comparte datos autorizados en segunda etapa; Fused Location permite filtros por radio y proximidad voluntaria, no seguimiento. Chat, reportes remotos, asistencia real, IA y edad quedan fuera del mínimo si no se implementan con garantías.

**Nivel 1 — Prioridad académica:** P-00 a P-13: cuatro REST, cuatro bases Room, persistencia relacional del dominio, acciones y estados reales, MVVM y pruebas.

**Nivel 2 — Ampliación:** P-14 a P-19: Firebase Auth, Firestore, Maps Compose y Fused Location.

**Nivel 3 — Posterior:** validación real de asistencia QR, moderación IA, verificación de edad, sincronización avanzada.

## 14. Consideraciones y límites

Esta revisión conserva los 20 prompts P-00 a P-19, contexto común, auditoría, distribución y comandos de la guía anterior. Se basa en la inspección previa del código fuente de `develop` en el commit indicado, particularmente Config, modelos, FakeData, pantallas y Graphs, y en la arquitectura de Curio y Pokédex. Los esquemas, contratos, nombres y ramas son propuestas, no implementaciones verificadas. La aplicación no se ha ejecutado en un emulador y no se han realizado llamadas autenticadas a los proveedores. Verificar el HEAD actual, cuotas, licencias de caché, claves y configuración antes de implementar. No hay horarios ni estimaciones de duración. Mantener REST y Room como prioridad; los SDK son ampliaciones y no deben bloquear la entrega académica.

Fuentes de código: [develop analizado](https://github.com/FSAguilar/ProyectoProgra3-Grupo2/tree/5ff02d595af09f279566e2e2787af210b9399225), [modelos](https://github.com/FSAguilar/ProyectoProgra3-Grupo2/tree/5ff02d595af09f279566e2e2787af210b9399225/app/src/main/java/com/example/vamospues/model), [navegación](https://github.com/FSAguilar/ProyectoProgra3-Grupo2/tree/5ff02d595af09f279566e2e2787af210b9399225/app/src/main/java/com/example/vamospues/ui/navigation), [Curio](https://github.com/nachocar64/Practica-APIs/tree/main/app/src/main/java/com/example/practicaapis/data) y ZIP PokeApiEjemplo(5).
