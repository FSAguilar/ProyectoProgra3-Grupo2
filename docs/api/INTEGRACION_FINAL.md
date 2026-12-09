# Integración final de VamosPues

P-09 integra las Edge Functions de SQLite Cloud en la aplicación Android. El contrato vigente es [OpenAPI 0.3.0](openapi.yaml). Las firmas entre componentes y el reparto del código están en [Contratos Android](android-contracts.md).

## Arquitectura y persistencia

`Compose → ViewModel → Repository → RemoteDataSource → ApiService (Retrofit/OkHttp)`. Los DTO representan el contrato, los mappers los convierten a modelos de dominio y los ViewModels exponen estado observable. La UI se comunica con los repositorios por medio de los ViewModels.

`VamosPuesDependencias` comparte `RemoteLobbyRepository` e `IdentidadPruebaRemota`. SQLite Cloud persiste usuarios, categorías, lobbies y participaciones. El repositorio consulta al suscribirse o reintentar, refresca después de una escritura confirmada y descarta resultados de una sesión anterior. Ante un error se informa el fallo en la UI. `VamosPuesDatabase`, sus esquemas y pruebas históricas siguen en el proyecto.

| Integración | Almacenamiento |
|---|---|
| Geoapify | `location.db` para resultados de búsqueda y autocompletado |
| Calendarific | `calendar.db` para feriados por país y año |
| Open-Meteo | `weather.db` para pronóstico. Las ubicaciones privadas quedan fuera de las consultas |
| QR Server | `cacheDir/qr_demo` para la integración de PNG conservada. Check-in demo usa un gráfico local |

## Operaciones REST

Las rutas son relativas a `/v2/functions/`. Los errores de negocio conservan HTTP, código y mensaje; los fallos de red, gateway y JSON inválido se distinguen. Los POST conservan su método y carecen de reintento automático.

| Área | GET | POST |
|---|---|---|
| Categorías (5) | `get-categorias`, `get-categoria` | `crear-categoria`, `actualizar-categoria`, `eliminar-categoria` |
| Lobbies (9) | `get-lobbies`, `get-lobby`, `get-lobbies-categoria`, `get-lobbies-detalle`, `get-lobbies-publicos-activos`, `get-mis-lobbies` | `crear-lobby`, `actualizar-lobby`, `eliminar-lobby` |
| Moderación (2) | `get-lobbies-pendientes` | `revisar-lobby` |
| Participaciones (5) | `get-participaciones` | `crear-participacion`, `actualizar-participacion`, `eliminar-participacion`, `resolver-solicitud` |
| Usuarios (5) | `get-usuarios`, `get-usuario` | `crear-usuario`, `actualizar-usuario`, `eliminar-usuario` |

Crear lobby exige `201 CREATED` con ID. Actualizar, eliminar y revisar exigen `200`, su código de contrato y su payload. La cola exige `200 OK` con una lista; `[]` es un éxito. Los enum separan cuenta `ACTIVA` de lobby `ACTIVO`. Al crear o editar, la hora local y zona de la solicitud se convierten a `America/La_Paz` conservando el instante y se envían a precisión de segundos. Las fechas de unión se leen como instantes.

## Configuración DEBUG

1. Ejecutar la variante `debug` desde Android Studio con `MODO_DEMO=false`.
2. Abrir **VamosPues · Credencial DEBUG** desde el lanzador. Introducir la credencial autorizada en la pantalla, pulsar **Activar** y luego **Ir a VamosPues**.
3. En **Explorar**, usar **Reintentar** si la primera lectura ocurrió antes de configurar la credencial. En **Perfil**, elegir un perfil de prueba ya provisionado. El revisor se elige explícitamente.
4. Al terminar, quitar la selección en Perfil y borrar la credencial en la entrada DEBUG.

El token de SQLite Cloud vive en memoria y se envía únicamente al origen configurado. La pantalla y el acceso compartido se limitan a DEBUG. Mantener el token fuera del código, BuildConfig y Git. Demo y previews usan datos de ejemplo.

## Pruebas

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:compileReleaseKotlin
.\gradlew.bat :app:connectedDebugAndroidTest
```

Las pruebas del dominio remoto usan MockWebServer. Cubren rutas, cuerpos, Bearer, respuestas incompletas, errores, cambio de actor, invalidación y ausencia de reintento de POST. Las instrumentadas cubren cableado y las bases conservadas. Las tres pruebas llamadas `*RemoteLiveTest` son consultas externas opcionales. JUnit las omite si la bandera de entorno del proveedor no vale `true`.

| Prueba opcional | Bandera |
|---|---|
| `LocationRemoteLiveTest.buscaPlazaMurilloEnBolivia` | `VAMOSPUES_GEOAPIFY_LIVE` |
| `CalendarRemoteLiveTest.consultaFeriadosRealesDeBolivia` | `VAMOSPUES_CALENDARIFIC_LIVE` |
| `WeatherRemoteLiveTest.consultaPronosticoRealDeLaPaz` | `VAMOSPUES_OPENMETEO_LIVE` |

## Límites y verificación manual

| Caso | Estado |
|---|---|
| Privados | El servidor decide la visibilidad. Detalle no recibe código de invitación ni karma del organizador. Mis lobbies no recibe ubicación ni check-in propio. |
| Participantes | Una lista vacía y una lista no disponible tienen mensajes distintos. El total de confirmados viene del servidor y se conserva aun cuando falle el listado. |
| Check-in, chat y reportes | El check-in puede consultar la elegibilidad y la asistencia existente. QR y GPS no registran asistencia real. Chat y reportes remotos siguen pendientes. |
| Offline | Las lecturas del dominio pueden fallar y reintentarse. Las cachés auxiliares tienen sus propias políticas de retención. |
| Autenticación | Los perfiles son identidades de prueba y la credencial es compartida. La autorización individual requiere un backend autenticado. |

Queda por verificar contra la instancia desplegada el cambio de actor, el acceso a privados y la recuperación de lecturas tras reconectar. Probar publicación, revisión, disputa por el último cupo y persistencia remota requiere autorización explícita para escribir en SQLite Cloud.
