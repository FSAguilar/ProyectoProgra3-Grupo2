# Contratos Android de VamosPues · P-09A.3

[OpenAPI 0.3.0](openapi.yaml) define los métodos HTTP, parámetros y esquemas. Este documento fija las firmas Kotlin para implementar y probar los componentes en paralelo. Las rutas Retrofit se declaran como `functions/...` y se resuelven bajo `/v2/`.

## Propiedad de archivos

Las rutas Kotlin de la tabla son relativas a `app/src/main/java/com/upb/vamospues/`.

| Archivo | Propietario | Uso |
| --- | --- | --- |
| `model/ResumenLobby.kt` | A | Modelo compartido de listados y base del detalle |
| `model/DetalleLobbyRemoto.kt` | A | Modelo compartido para detalle y moderación |
| `model/ParticipanteVisible.kt` | A | Lectura parcial de una participación |
| `data/lobbies/LobbyLecturas.kt` | A | Implementa B |
| `data/lobbies/LobbyComandos.kt` | A | Implementa C |
| `data/lobbies/ModeracionComandos.kt` | A | Implementa C |
| `data/lobbies/ParticipacionComandos.kt` | A | Implementa D |
| `data/lobbies/RemoteLobbiesReadContract.kt` | A | Contrato para la adaptación final tras los PRs |
| `data/remote/vamospues/common/DecisionDto.kt` | A | Reutilizan C y D |
| `app/src/test/java/com/upb/vamospues/model/LobbyReadModelsTest.kt` | A | Semántica de conteos y visibilidad |
| `docs/api/android-contracts.md` | A | Contrato compartido |

B es propietario de los archivos de servicio, DTOs y mappers de sus lecturas, incluido el DTO de `get-lobby` (`LobbyDetalleDto`). D es propietario de los archivos de servicio, DTOs y mappers de participaciones, incluido el DTO de `get-participaciones` (`ParticipacionDetalleDto`). C es propietario de los archivos de comandos de lobby, moderación y composición del detalle. C compone con `LobbyLecturas` y `ParticipacionComandos`, usando los modelos compartidos. Las implementaciones y pruebas de cada persona pueden compilar con una implementación de prueba de la interfaz que necesitan.

## Modelos de lectura

- `ResumenLobby` conserva los campos comunes del listado. Los datos que dependen del endpoint se representan con `null`, incluidos nombres relacionados, zona, datos de ubicación, relación con el actor y conteo. Los nombres `categoria` y `organizador` corresponden a cadenas del payload.
- `participantesConfirmados: Int?` conserva el conteo total del servidor. `0` es un conteo conocido. `null` indica que la consulta no lo incluye. Para calcular cupos se usa `ResumenLobby.cuposDisponibles(): Int?`.
- `DetalleLobbyRemoto` conserva el resumen y los datos de dirección y referencia autorizados. En el resultado base de B, `participantesVisibles` es `null`. C agrega la lista de D para el mismo `lobbyId` y el mismo actor. `emptyList()` significa que la consulta devolvió cero filas visibles. Los fallos de esa consulta se conservan como fallos; el tamaño de la lista visible nunca reemplaza el conteo remoto.
- `ParticipanteVisible` conserva `lobbyId`, `usuarioId`, `fechaUnion: Instant`, `estado: EstadoParticipacion`, `checkInRealizado: Boolean` y `nombre: String?`. Los POST de participaciones devuelven un payload sin nombre. `fechaHora` del lobby es `LocalDateTime` y su zona, cuando viene, es `ZoneId`.
- Los mappers comparten las conversiones de dominio de `LobbyMappers.kt`. Las fechas, enums y enteros de bandera se convierten según OpenAPI. `ACTIVO` corresponde a lobby y `ACTIVA` a cuenta. La rehidratación de Room mantiene sus invariantes sobre participaciones; las proyecciones de la API se mapean a los modelos de lectura.

## C1 · Perfil autenticado remoto

Las funciones `vp2-me`, `vp2-crear-mi-perfil` y `vp2-actualizar-mi-perfil` usan `POST /v2/functions/{nombre}` con el cuerpo `{firebaseToken, datos}`. El UID y el correo proceden del token Firebase verificado; el cliente no envía actor, rol ni karma. `vp2-me` devuelve `404 USER_NOT_FOUND` si aún no existe el perfil. El payload privado exige `id`, `nombre`, `email`, `reputacionKarma`, `estado` y `rol`.

El token solo se envía al origen SQLite Cloud autorizado, nunca a APIs auxiliares, query strings o logs. El cliente debe distinguir `401` de `403`, no reintentar automáticamente escrituras POST y tratar un `404` inequívoco de `vp2-me` como perfil remoto ausente.

## Firmas de componentes

### Rutas backend `vp2-*`

Todas usan `POST /v2/functions/{nombre}` con `{firebaseToken, datos}`. Las operaciones no aceptan actor, rol ni karma del cliente. La identidad se obtiene del ID token verificado. Lecturas de perfil devuelven el email solo en el perfil propio; las lecturas públicas de lobby/categoría deben conservar proyecciones sin información privada. Categorías de escritura requieren ADMINISTRADOR; cola y revisión requieren REVISOR o ADMINISTRADOR; el resto requiere cuenta ACTIVA y valida propiedad en servidor. Las funciones generadas se enumeran en `backend/sqlitecloud/edge-functions/_shared/vp2-auth.js`.

Las cuatro interfaces están en `com.upb.vamospues.data.lobbies`. Devuelven `ApiCallResult<T>` para conservar HTTP, código y mensaje. El parámetro `usuarioId` identifica al actor de prueba de la operación, salvo en los endpoints de participación donde el propio actor también es el usuario de la participación. El servidor decide la visibilidad y las transiciones.

~~~kotlin
interface LobbyLecturas {
    suspend fun listarCategorias(): ApiCallResult<List<Categoria>>
    suspend fun obtenerCategoria(categoriaId: String): ApiCallResult<Categoria>
    suspend fun listarLobbies(): ApiCallResult<List<ResumenLobby>>
    suspend fun obtenerLobby(lobbyId: String, usuarioId: String): ApiCallResult<DetalleLobbyRemoto>
    suspend fun listarPorCategoria(categoriaId: String): ApiCallResult<List<ResumenLobby>>
    suspend fun listarDetalleAdministrativo(): ApiCallResult<List<ResumenLobby>>
    suspend fun listarPublicosActivos(): ApiCallResult<List<ResumenLobby>>
    suspend fun listarMisLobbies(usuarioId: String): ApiCallResult<List<ResumenLobby>>
}

interface LobbyComandos {
    suspend fun crearLobby(organizadorId: String, solicitud: SolicitudCrearLobby): ApiCallResult<String>
    suspend fun actualizarLobby(lobbyId: String, usuarioId: String, solicitud: SolicitudCrearLobby): ApiCallResult<Unit>
    suspend fun eliminarLobby(lobbyId: String, usuarioId: String): ApiCallResult<Unit>
}

interface ModeracionComandos {
    suspend fun listarPendientes(usuarioId: String): ApiCallResult<List<DetalleLobbyRemoto>>
    suspend fun revisarLobby(lobbyId: String, usuarioId: String, aprobar: Boolean): ApiCallResult<EstadoLobby>
}

interface ParticipacionComandos {
    suspend fun listarParticipaciones(lobbyId: String, usuarioId: String): ApiCallResult<List<ParticipanteVisible>>
    suspend fun participar(lobbyId: String, usuarioId: String, codigoInvitacion: String? = null): ApiCallResult<ParticipanteVisible>
    suspend fun cancelarParticipacion(lobbyId: String, usuarioId: String): ApiCallResult<ParticipanteVisible>
    suspend fun resolverSolicitud(lobbyId: String, usuarioId: String, participanteId: String, aprobar: Boolean): ApiCallResult<ParticipanteVisible>
    suspend fun eliminarParticipacion(lobbyId: String, usuarioId: String): ApiCallResult<ParticipanteVisible>
}
~~~

| Firma | Edge Function |
| --- | --- |
| `listarCategorias`, `obtenerCategoria` | GET `get-categorias`, GET `get-categoria?id` |
| `listarLobbies`, `obtenerLobby` | GET `get-lobbies`, GET `get-lobby?id&usuarioId` |
| `listarPorCategoria`, `listarDetalleAdministrativo` | GET `get-lobbies-categoria?categoriaId`, GET `get-lobbies-detalle` |
| `listarPublicosActivos`, `listarMisLobbies` | GET `get-lobbies-publicos-activos`, GET `get-mis-lobbies?usuarioId` |
| `crearLobby`, `actualizarLobby`, `eliminarLobby` | POST `crear-lobby`, POST `actualizar-lobby?id&usuarioId`, POST `eliminar-lobby?id&usuarioId` |
| `listarPendientes`, `revisarLobby` | GET `get-lobbies-pendientes?usuarioId`, POST `revisar-lobby?id&usuarioId` |
| `listarParticipaciones`, `participar` | GET `get-participaciones?lobbyId&usuarioId`, POST `crear-participacion` |
| `cancelarParticipacion`, `resolverSolicitud` | POST `actualizar-participacion?lobbyId&usuarioId`, POST `resolver-solicitud?lobbyId&usuarioId&participanteId` |
| `eliminarParticipacion` | POST `eliminar-participacion?lobbyId&usuarioId`, reservado para limpieza |

C devuelve el ID del payload de creación al publicar y el estado del payload de revisión al moderar. Actualizar y eliminar un lobby comunican el éxito con `Unit`. C y D usan `com.upb.vamospues.data.remote.vamospues.common.DecisionDto(aprobar: Boolean)` para el cuerpo `{"aprobar":...}` de revisión y resolución. La cancelación usa la actualización de participación. La eliminación queda como operación independiente.

## Lecturas para la integración final

`RemoteLobbiesReadContract` vive en `com.upb.vamospues.data.lobbies`. La adaptación final de A resolverá el actor de sesión y expondrá a UI los resultados de dominio con el tipo `Resultado` existente.

~~~kotlin
interface RemoteLobbiesReadContract {
    fun observarPublicosActivos(): Flow<Resultado<List<ResumenLobby>>>
    fun observarMisLobbies(): Flow<Resultado<List<ResumenLobby>>>
    fun observarLobby(lobbyId: String): Flow<Resultado<DetalleLobbyRemoto?>>
    suspend fun obtenerLobby(lobbyId: String): Resultado<DetalleLobbyRemoto?>
}
~~~

El contrato local sigue atendiendo sus consumidores actuales, incluidos Explorar, Detalle, Mis lobbies, Perfil, Crear lobby, Check-in y Moderación. Los helpers de UI que necesiten los modelos remotos se preparan y prueban por separado. A adapta las firmas globales y conecta esos helpers después de integrar los PRs de B, C y D.
