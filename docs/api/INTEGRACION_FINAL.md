# Integración final de VamosPues

La aplicación Android usa Firebase Authentication y las Edge Functions vp2 de SQLite Cloud. Los contratos vigentes están en [OpenAPI](openapi.yaml) y [C0](C0-AUTH-CONTRACTS.md).

## Arquitectura y persistencia

`Compose → ViewModel → Repository → RemoteDataSource → ApiService (Retrofit/OkHttp)`. Los DTO representan el contrato, los mappers los convierten a modelos de dominio y los ViewModels exponen estado observable. La UI se comunica con los repositorios por medio de los ViewModels.

`VamosPuesDependencias` comparte `FirebaseAuthRepository`, `CoordinadorSesion` y `RemoteLobbyRepository` en modo real. SQLite Cloud persiste usuarios, categorías, lobbies y participaciones. El repositorio consulta al suscribirse o reintentar, refresca después de una escritura confirmada y descarta resultados de una sesión anterior. Ante un error se informa el fallo en la UI. `VamosPuesDatabase`, sus esquemas y pruebas históricas siguen en el proyecto.

| Integración | Almacenamiento |
|---|---|
| Geoapify | `location.db` para resultados de búsqueda y autocompletado |
| Calendarific | `calendar.db` para feriados por país y año |
| Open-Meteo | `weather.db` para pronóstico. Las ubicaciones privadas quedan fuera de las consultas |
| QR Server | `cacheDir/qr_demo` para la integración de PNG conservada. Check-in demo usa un gráfico local |

## Operaciones REST

El cliente real usa `POST /v2/functions/vp2-*` con el cuerpo `{firebaseToken, datos}`. Los datos de actor se resuelven en el servidor. Cancelar una participación usa `vp2-actualizar-participacion`. El borrado de una participación cancelada usa `vp2-eliminar-participacion`. Las solicitudes de creación y edición de lobbies convierten la fecha y hora a `America/La_Paz` a precisión de segundos. Los contratos y respuestas están en [OpenAPI](openapi.yaml).

## Configuración para la presentación

1. Ejecutar la variante `debug` con `MODO_DEMO=false`.
2. Registrar una cuenta o iniciar sesión. Si el correo está pendiente, abrir el enlace y pulsar **Ya verifiqué mi correo**. El botón **Reenviar correo** vuelve a solicitar el mensaje.
3. Si falta el perfil, completar un nombre de 2 a 80 caracteres. Después se habilita el grafo principal. La cola de revisión requiere un rol autorizado y una cuenta activa.
4. Las Edge Functions desplegadas manualmente deben apuntar a `vamospues_dbbuc.db`. Android conserva la URL del gateway configurada y no elige la base.

El regreso a primer plano y los 403 de negocio solicitan una revalidación del perfil. La consulta propia no emite esa señal. Una revalidación sin cambios conserva el actor y la pantalla. El modo demo usa sus datos simulados.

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
