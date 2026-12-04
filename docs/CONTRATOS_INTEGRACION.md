# Contratos de integración de VamosPues

Referencia histórica P-00 · Base inspeccionada `5ff02d5`. Las firmas de infraestructura ya existen. Las firmas de integración y la asignación A/B/C/D quedan propuestas para que el equipo las ratifique antes de tocar archivos compartidos.

## Configuración disponible

- AGP 9.5.1 con Kotlin integrado 2.2.10, Compose Compiler 2.2.10 y wrapper Gradle 9.6.0. Se conserva la configuración de Kotlin integrado.
- Retrofit y Gson Converter 3.0.0, OkHttp y MockWebServer 4.12.0, Room 2.8.4, Lifecycle 2.9.4 y Coroutines 1.10.2. Room Compiler entra por KSP 2.3.9, que registra sus fuentes con Kotlin integrado. Room Testing está en `androidTest`. MockWebServer y Coroutines Test están en `test`.
- El plugin `androidx.room` exporta a `app/schemas`. Cada equipo entrega el JSON generado de su base, con `version = 1` y `exportSchema = true`. Usar migraciones explícitas al cambiar un esquema publicado.
- `com.example.vamospues.data.remote.RetrofitClient.crear(baseUrl: String): Retrofit`. Cada módulo conserva su instancia de servicio con `RetrofitClient.crear(BASE_URL).create(Service::class.java)`. Retrofit requiere barra final en la URL base. OkHttp comparte cliente y no registra peticiones.
- `com.example.vamospues.util.Resultado<out T>`, `Resultado.Exito<T>(datos: T)` y `Resultado.Error(mensaje: String)`.
- `com.example.vamospues.BuildConfig.GEOAPIFY_API_KEY: String` y `CALENDARIFIC_API_KEY: String`, leídas del `local.properties` ignorado por Git. Valor ausente o en blanco produce cadena vacía. El repositorio detecta ausencia antes de llamar al proveedor. BuildConfig queda en el APK. Solo usar credenciales autorizadas para uso público en clientes y nunca registrar URLs con claves.
- `Config.MODO_DEMO: Boolean` es falso por defecto. `MODO_DEMO=true` en `local.properties` habilita únicamente debug. El método `@Composable fun modoDemoEnUi(): Boolean` de `Config` también habilita previews de debug. Release queda siempre en falso. Cada flujo debe elegir repositorio o fixtures antes de crear su estado y aislar callbacks demo de Room y HTTP. Los grafos y pantallas actuales aún requieren esa migración, incluso con el selector oculto. Los filtros de categoría y radio siguen disponibles en normal.

Ejemplo de entradas opcionales en el `local.properties` de la raíz:

```properties
MODO_DEMO=false
GEOAPIFY_API_KEY=
CALENDARIFIC_API_KEY=
```

## Propiedad propuesta y Organización de Archivos (COR-01)

Tras COR-01, se han unificado contratos duplicados y reorganizado la estructura de archivos por responsabilidades:
- `data/lobbies/SolicitudCrearLobby.kt`: Declaración única de la solicitud de creación de lobby (independiente de constantes internas de Room, con zona por defecto `ZoneId.of("America/La_Paz")`).
- `data/lobbies/LobbiesRepository.kt`: Interfaz del repositorio de lobbies (`com.example.vamospues.data.lobbies`).
- `data/lobbies/IdentidadLocal.kt`: Contrato de identidad local (`com.example.vamospues.data.lobbies`).
- `data/lobbies/AutoridadModeracionLocal.kt`: Contrato de autorización local (`com.example.vamospues.data.lobbies`).
- `data/lobbies/AutoridadModeracionPorRol.kt`: Implementación provisional de autorización local (`com.example.vamospues.data.lobbies`).
- `data/local/lobby/IdentidadLocalDao.kt`: Implementación de identidad local basada en Room (`com.example.vamospues.data.local.lobby`).
- `ui/screens/detalle/EventoParticipacion.kt`: Eventos de participación utilizados por la capa de presentación (`com.example.vamospues.ui.screens.detalle`).
- `data/mappers/LobbyMappers.kt`: Mappers de lobbies y rehidratación de Room a modelos de dominio (`com.example.vamospues.data.mappers`).
- Se eliminó `data/lobbies/LobbiesContratos.kt`.

## Dominio y persistencia principal

Los IDs son `String` opacos y estables. Usar UUID para filas propias nuevas. Navegar con `Rutas.detalle(lobbyId: String): String` y `Rutas.checkin(lobbyId: String): String` para codificar una sola vez. Leer `Rutas.ARG_LOBBY_ID` y resolver en el repositorio. En P-13, `moderacion/{lobbyId}` observa el lobby persistido en modo normal. Demo usa el argumento como variante visual. La cola de revisión local incluye publicaciones privadas mediante una proyección de título y descripción sin ubicación ni invitación.

`VamosPuesDatabase` (`vamospues.db`) tendrá cuatro tablas:

| Tabla | Campos |
| --- | --- |
| `usuarios` | `id` PK, `nombre`, `email`, `reputacionKarma`, `estado`. |
| `categorias` | `id` PK, `nombre`, `requiereVerificacionEdad`. |
| `lobbies` | `id` PK, `organizadorId` FK usuarios, `categoriaId` FK categorias, `titulo`, `descripcion`, `fechaHora`, `zonaId`, `cupoMaximo`, `tipoAcceso`, `visibilidad`, `codigoInvitacion`, `nivel`, `estado`, `latitud`, `longitud`, `nombreLugar`, `direccion`, `referencia`. |
| `participaciones` | PK compuesta `(lobbyId, usuarioId)`, ambas FK, `fechaUnion`, `estado`, `checkInRealizado`. Indexar `usuarioId` y las FK de lobbies. |

Persistir códigos de estado explícitos y estables para los seis estados de lobby y los enums. Asociaciones de lobby, organizador, categoría y participaciones se leen como una instantánea transaccional. La fábrica interna recibe relaciones resueltas y estados persistidos, valida referencias, duplicados y cupos, crea una instancia canónica de cada usuario por instantánea y restaura `Usuario.crea`, `Usuario.participaciones` y `Lobby.participaciones` con las mismas instancias de participación. `Participacion` ya tiene constructor interno con estado, fecha y check-in. La lectura no ejecuta `crearLobby`, `unirseALobby`, `confirmar`, `cambiarEstado` ni moderación. No persistir historial de análisis simulado.

Conservar `Lobby.fechaHora: LocalDateTime` y `Participacion.fechaUnion: LocalDateTime`. Persistir fecha y hora del evento como ISO local con `zonaId` IANA explícita. Regla inicial para Bolivia `America/La_Paz`, sin depender de la zona del dispositivo. El dato persistido de unión es un instante UTC ISO, convertido a la zona del evento al rehidratar. Usar `Clock` inyectable para validar vigencia y fechas relativas. El formulario conserva selectores nativos y combina fecha y hora con `LocalDateTime.of(fecha, hora)`.

Identidad local propuesta: guardar solo el ID seleccionado, resolver el usuario en `usuarios` y emitir `null` mientras falte identidad. Se provee desde la composición raíz. Los comandos resuelven al actor desde esa fuente y verifican el usuario en la transacción. El actor no viene de un callback ni de un texto editable. Una identidad local no constituye autenticación remota.

## Firmas vigentes de las interfaces

```kotlin
data class SolicitudCrearLobby(
    val titulo: String,
    val descripcion: String,
    val fechaHora: LocalDateTime,
    val zona: ZoneId = ZoneId.of("America/La_Paz"),
    val cupoMaximo: Int,
    val tipoAcceso: TipoAcceso,
    val visibilidad: Visibilidad,
    val categoriaId: String,
    val ubicacion: Ubicacion,
    val nivel: NivelHabilidad,
)

interface IdentidadLocal {
    fun observarUsuarioActual(): Flow<Usuario?>
    suspend fun obtenerUsuarioActual(): Usuario?
}

interface LobbiesRepository {
    fun observarCategorias(): Flow<Resultado<List<Categoria>>>
    fun observarPublicosActivos(): Flow<Resultado<List<Lobby>>>
    fun observarMisLobbies(): Flow<Resultado<List<Lobby>>>
    fun observarLobby(lobbyId: String): Flow<Resultado<Lobby?>>
    suspend fun obtenerLobby(lobbyId: String): Resultado<Lobby?>
    suspend fun crearLobby(solicitud: SolicitudCrearLobby): Resultado<String>
    suspend fun participar(lobbyId: String, codigoInvitacion: String? = null): Resultado<EstadoParticipacion>
    suspend fun cancelarParticipacion(lobbyId: String): Resultado<EstadoParticipacion>
    suspend fun resolverSolicitud(
        lobbyId: String, participanteId: String, aprobar: Boolean,
    ): Resultado<EstadoParticipacion>
}

sealed interface EventoParticipacion {
    data class Actualizada(val lobbyId: String, val estado: EstadoParticipacion) : EventoParticipacion
    data class Fallida(val lobbyId: String, val mensaje: String) : EventoParticipacion
}
```

`Exito(null)` representa inexistencia o acceso denegado en lectura por ID para evitar revelar lobbies privados. Limitar la lectura a la identidad actual y volver a resolver cuando cambie. Entregar solo la proyección autorizada a UI. `Exito(emptyList())` representa una consulta válida sin filas. Los errores no reemplazan datos locales válidos. En cachés remotas el repositorio debe ofrecer dato disponible y estado de actualización por separado, con claves que incluyan parámetros relevantes.

Crear genera ID, vincula al actor y deja el lobby en `PendienteModeracion`. Los códigos de invitación se generan fuera del formulario para lobbies privados y la UI autorizada decide si los muestra. Participar devuelve `CONFIRMADA` o `PENDIENTE` según acceso y reglas. Cancelar devuelve `CANCELADA`; resolver devuelve `CONFIRMADA` o `RECHAZADA`. Definir dentro de la transacción la repetición del comando, validar privacidad, invitación, elegibilidad, cuenta, fecha, rol, participación existente y último cupo. Confirmar y actualizar estado del lobby en la misma transacción. El Flow es la fuente de verdad después del comando. C puede emitir `EventoParticipacion` desde su ViewModel para feedback puntual después de que termine el comando. `Actualizada` solo se emite después del commit y la UI consume cada evento una vez. Los eventos demo se generan en memoria. No se habilita check-in real. En detalle, `accionPorDefecto(lobby: Lobby, usuario: Usuario): AccionDetalle` sigue siendo una función de presentación.

## Coordenadas

`Ubicacion.calcularDistanciaA(otra: Ubicacion): Double` usa Haversine, devuelve metros y es independiente de Android. Coordenadas WGS84 en grados decimales, latitud primero y longitud después en el dominio. Validar finitud y rangos `[-90, 90]` y `[-180, 180]` al importar o registrar. Fixture manual público para pruebas: Plaza Murillo, La Paz, latitud aproximada `-16.4956`, longitud `-68.1336`.

## Contratos de UI y navegación

Mantener los componentes compartidos bajo `ui/components`, desacoplados de Room y Retrofit. Las firmas actuales usan `Modifier = Modifier` como último parámetro salvo donde se indica.

```kotlin
LobbyCard(titulo: String, subtitulo: String, ubicacionTexto: String,
    cuposTexto: String, cuposProgress: Float, nivelTexto: String,
    onClick: () -> Unit, modifier: Modifier = Modifier)
CupoIndicator(text: String, progress: Float, modifier: Modifier = Modifier)
EstadoChip(text: String, modifier: Modifier = Modifier, contentColor: Color = Color.Unspecified)
UbicacionBlock(nombreLugar: String, direccion: String, referencia: String,
    onComoLlegarClick: () -> Unit, modifier: Modifier = Modifier)
ParticipanteItem(nombre: String, estadoTexto: String, modifier: Modifier = Modifier)
DemoEstadoSelector(estados: List<String>, estadoActual: String,
    onEstadoSelected: (String) -> Unit, modifier: Modifier = Modifier)
```

- A y C entregan `onLobbyClick: (String) -> Unit` con ID exclusivamente.
- B conserva `onVolver: () -> Unit` y `onPublicar: (SolicitudCrearLobby) -> Unit`.
- C conserva `onAccion: (AccionDetalle) -> Unit` en Detalle y `onCheckIn: (String) -> Unit` en su grafo.
- Estados de carga, vacío y error reutilizan `PantallaCargando`, `PantallaVacia` y `PantallaError`.

## Integración P-13

- El flujo normal permite seleccionar explícitamente un perfil local de prueba en Perfil. La selección vive en memoria y se repite tras reiniciar. Los perfiles conservan sus filas de Room y se inicializan sin sobrescribir su estado. La revisión local se habilita en debug al seleccionar explícitamente el perfil de revisor. Release carece de esa autorización de prueba.
- Las categorías oficiales se inicializan de forma idempotente al observarlas. Crear lobby conserva el borrador en su ViewModel y comparte la fecha seleccionada con Calendarific. El repositorio devuelve el ID tras la escritura y el grafo abre el estado real de publicación.
- `LobbiesRepository` incluye lectura de lobbies, revisión, actualización y eliminación. Los ViewModels usan la interfaz. Los comandos conservan sus validaciones y transacciones en Room.
- Explorar y Mis lobbies observan Room. Detalle deriva acciones del usuario y del agregado autorizado. Geoapify y Cómo llegar solo reciben ubicaciones públicas. Open-Meteo utiliza la consulta estructurada. Check-in normal muestra asistencia únicamente desde el dato guardado. El QR demo usa un identificador genérico.
- El UML de dominio añade `Lobby.zona: ZoneId`, con valor por defecto `America/La_Paz`, y `Lobby.puedeVerUbicacion(usuarioId: String): Boolean`. La regla de transición del estado se comparte con el repositorio. La rehidratación conserva el agregado y toma la zona de la columna existente `lobbies.zonaId`. El esquema y la versión de Room se conservan.
