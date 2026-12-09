# Handoff de lecturas · P-09B (persona B → A)

Rama: `feature/vp-api-lecturas`. Contratos base: [android-contracts.md](android-contracts.md) y [OpenAPI 0.3.0](openapi.yaml).
Este PR no cambia `LobbiesRepository`, `VamosPuesDependencias` ni ningún archivo de A. La UI sigue usando el repositorio local. Este documento indica qué debe cambiar A en la activación final (P-09A.4).

Las rutas Kotlin son relativas a `app/src/main/java/com/example/vamospues/`.

## 1. Qué entrega B

### Capa de datos (P-09B.1)

| Archivo | Contenido |
| --- | --- |
| `data/remote/vamospues/categorias/CategoriaDtos.kt` | `CategoriaDto`, `CrearCategoriaDto`, `ActualizarCategoriaDto` |
| `data/remote/vamospues/categorias/CategoriasApiService.kt` | GET `get-categorias`, GET `get-categoria?id`, POST `crear-categoria`, POST `actualizar-categoria?id`, POST `eliminar-categoria?id` (sin cuerpo) |
| `data/remote/vamospues/categorias/CategoriasRemoteDataSource.kt` | Ejecución con `ApiCallExecutor`; `crear()` usa `RetrofitClient.crearVamosPues()` |
| `data/remote/vamospues/lobbies/read/LobbyLecturaDtos.kt` | Un DTO por proyección: `LobbyDto`, `LobbyDetalleDto`, `LobbyCategoriaDto`, `LobbyAdministrativoDto`, `LobbyPublicoDto`, `MisLobbyDto` |
| `data/remote/vamospues/lobbies/read/LobbiesLecturaApiService.kt` | GET `get-lobbies`, `get-lobby?id&usuarioId`, `get-lobbies-categoria?categoriaId`, `get-lobbies-detalle`, `get-lobbies-publicos-activos`, `get-mis-lobbies?usuarioId` |
| `data/remote/vamospues/lobbies/read/LobbiesLecturaRemoteDataSource.kt` | Ejecución con `ApiCallExecutor` |
| `data/remote/vamospues/lobbies/read/LobbyLecturasRemotas.kt` | **Implementación de `LobbyLecturas`**. `LobbyLecturasRemotas.crear()` para producción |
| `data/remote/vamospues/lobbies/read/LecturaResultados.kt` | `mapearLectura` (interno), `esLobbyNoEncontrado()`, `mensajeLectura()`, `aResultadoLectura()`, `aResultadoDetalle()` |
| `data/mappers/CategoriaRemoteMappers.kt` | `CategoriaDto.aDominio()`, bandera 0/1 ↔ Boolean, DTO de escritura desde `Categoria` |
| `data/mappers/LobbyRemoteMappers.kt` | `aResumen()` por proyección, `MisLobbyDto.aResumen(usuarioId)`, `LobbyDetalleDto.aDetalle(usuarioId)` |

Las 11 operaciones de B (5 de categorías y 6 de lobbies) están en los services. Crear, actualizar y eliminar categoría solo existen como capa de datos y no tienen pantalla.

### Presentación (P-09B.2)

| Archivo | Contenido |
| --- | --- |
| `ui/screens/explorar/ExplorarRemoto.kt` | `construirEstadoExplorarRemoto(...)`, `ResumenLobby.aExplorarItem(origen)`, `ResumenLobby.esVisibleEnExplorar()` |
| `ui/screens/explorar/ExplorarViewModel.kt` | `categoriasExplorar()` y `coincideCategoriaExplorar()` pasan a ser funciones internas compartidas. El comportamiento no cambia |
| `ui/screens/mislobbies/MisLobbiesPresentacion.kt` | `MisLobbyItem`, `misLobbiesDe(Usuario, List<Lobby>)` (local), `misLobbiesDesdeResumenes(String, List<ResumenLobby>)` (remoto), helpers de cupos e historial |
| `ui/screens/mislobbies/MisLobbiesScreen.kt` | `MisLobbiesUiState.Contenido` contiene `List<MisLobbyItem>` en lugar de `List<Lobby>`. La pantalla se ve igual |

**Cambio de comportamiento local deliberado:** en Mis lobbies → Participaciones, una participación propia `CANCELADA` o `RECHAZADA` aparece en *Historial* («30 ene · Participación cancelada»), no en «Próximo encuentro». Esto sigue la guía: el historial incluye cancelado y rechazado. El caso Finalizado/Bloqueado («fecha · Finalizado · Asististe») se conserva.

## 2. Semántica que A debe respetar

### Resultados de `LobbyLecturas`

- Un éxito exige HTTP 200, `success=true`, `code="OK"` y un payload presente. Cualquier otra combinación se convierte en `Failure(INVALID_JSON)`, que es un error de contrato.
- Un campo requerido ausente, una fecha no ISO, una zona inválida, un enum desconocido, una bandera distinta de 0/1, coordenadas fuera de rango, `cupoMaximo < 1`, `participantesConfirmados` fuera de `0..cupoMaximo` o un elemento `null` en la lista producen `INVALID_JSON` para **toda** la respuesta. No se descartan filas en silencio.
- Comprobaciones de identidad:
  - `obtenerCategoria` exige `id` igual al solicitado.
  - `obtenerLobby` exige `id` igual al solicitado.
  - `listarPorCategoria` exige que cada fila tenga el `categoriaId` solicitado.
  - `listarMisLobbies` exige `esOrganizador == (organizadorId == usuarioId)` y que cada fila tenga relación con el actor, ya sea como organizador o con `estadoParticipacion`.
- Los fallos de negocio, de gateway, de red y de acceso se propagan sin cambios: `BUSINESS`, `GATEWAY`, `IO`, `ACCESS_UNAVAILABLE` y `ORIGIN_REJECTED`, con HTTP, `code` y `message`.

### Campos de `ResumenLobby` por endpoint

| Endpoint | Conteo | Ubicación | Nombres | Relación con el actor |
| --- | --- | --- | --- | --- |
| `get-lobbies-publicos-activos` | sí | lat/lon/nombreLugar | sí | `null` (no depende del actor) |
| `get-mis-lobbies` | sí | **null** | sí | `esOrganizador`, `estadoParticipacion` |
| `get-lobby` → `DetalleLobbyRemoto` | sí | completa + `direccion`/`referencia` | sí | `esOrganizador` derivado de `organizadorId == usuarioId` |
| `get-lobbies-categoria` | sí | null | null | null |
| `get-lobbies` (admin) | **null** | null | null | null |
| `get-lobbies-detalle` (admin) | null | null | solo nombres | null |

`DetalleLobbyRemoto.participantesVisibles` siempre es `null` en la salida de B. C compone la lista de D. `get-lobby` no devuelve `codigoInvitacion`.

### Ausencia frente a error en el detalle

`aResultadoDetalle()` convierte **solo** `BUSINESS + 404 + LOBBY_NOT_FOUND` en `Resultado.Exito(null)`. `USER_NOT_FOUND`, un 404 del gateway sin envelope, 403 y los errores de red siguen siendo `Resultado.Error`. No hay que recurrir a `get-lobbies`/`get-lobbies-detalle` para recuperar un detalle con 404.

## 3. Cambios que A debe activar (P-09A.4)

### 3.1 `data/lobbies/LobbiesRepository.kt`

~~~kotlin
fun observarPublicosActivos(): Flow<Resultado<List<ResumenLobby>>>   // antes List<Lobby>
fun observarMisLobbies(): Flow<Resultado<List<ResumenLobby>>>        // antes List<Lobby>
// observarLobby / obtenerLobby -> DetalleLobbyRemoto? (consumidores de C, ver detalle-handoff.md)
~~~

`observarCategorias()` conserva su firma. En `RemoteLobbyRepository`:

~~~kotlin
override fun observarCategorias() = refrescable { lecturas.listarCategorias().aResultadoLectura("cargar las categorías") }
override fun observarPublicosActivos() = refrescable { lecturas.listarPublicosActivos().aResultadoLectura("cargar los lobbies") }
override fun observarMisLobbies() = refrescablePorActor { actor ->
    if (actor == null) Resultado.Exito(emptyList())
    else lecturas.listarMisLobbies(actor.id).aResultadoLectura("cargar tus lobbies")
}
override suspend fun obtenerLobby(lobbyId: String) = actorId()?.let { lecturas.obtenerLobby(lobbyId, it).aResultadoDetalle() }
    ?: Resultado.Error("Selecciona un perfil para ver el lobby.") // la política exacta sin sesión la decide A/C
~~~

`refrescable`/`refrescablePorActor` representan el `combine(revision, identidad)` con `flatMapLatest { flow { emit(...) } }` de la guía (A5). Requisitos de A:
- Tras cada escritura confirmada, incluidas moderación y participación, A incrementa la revisión.
- Al cambiar de actor no se emiten datos del actor anterior.

`LobbyRepository` (Room) debe adaptar las mismas dos firmas. Una opción es `lobbies.map { it.aResumenLocal(actorId) }`, que calcula `participantesConfirmados` desde la instantánea completa y `estadoParticipacion` desde la participación propia. Otra es separar su interfaz local. `androidTest/.../LobbyRepositoryTest.kt:394` solo usa `.id`, así que compila con ambos tipos.

### 3.2 `ui/screens/explorar/ExplorarViewModel.kt`

Firma de `construirEstado`: `resultadoLobbies: Resultado<List<ResumenLobby>>`. El cuerpo se reemplaza por:

~~~kotlin
private fun construirEstado(resultadoLobbies, resultadoCategorias, categoria, radioKm, origen): ExplorarUiState =
    construirEstadoExplorarRemoto(resultadoLobbies, resultadoCategorias, categoria, radioKm, origen, LocalDate.now(clock))
~~~

`combine`, `stateIn`, `reintentar()`, `establecerOrigenManual()` y la factory no cambian. `ExplorarScreen.aplicarVarianteDemo` sigue usando `FakeData`/`Lobby` solo en modo demo y no depende del repositorio.

Comportamiento garantizado:
- Solo se muestran lobbies `PUBLICO` + `Activo`.
- Los cupos salen de `participantesConfirmados`.
- Un conteo ausente produce `ExplorarUiState.Error`; nunca se muestra 0.
- Sin coordenadas aparece «Ubicación no disponible» y el lobby no se filtra por radio.
- Con origen y coordenadas reales se filtra por radio.

### 3.3 `ui/screens/mislobbies/MisLobbiesViewModel.kt`

~~~kotlin
is Resultado.Exito -> if (usuario == null) MisLobbiesUiState.Contenido(emptyList(), emptyList())
                     else misLobbiesDesdeResumenes(usuario.id, resultado.datos)
~~~

Solo cambia esa línea; `misLobbiesDe` local queda para `MisLobbiesGraph` (demo) y tests. **Atención (A5):** hoy `combine(identidad, observarMisLobbies())` puede combinar el usuario nuevo con la lista del anterior durante un instante. Si `RemoteLobbyRepository` emite por actor con `flatMapLatest`, conviene que el resultado incluya el actor consultado o que el ViewModel ignore las emisiones cuyo actor ≠ `usuario.id`.

### 3.4 Perfil: `PerfilUiState.kt`, `PerfilScreen.kt`, `IdentidadPruebaViewModel.kt` (A)

`PerfilUiState.Contenido.historial: List<Lobby>` → `List<ResumenLobby>`.

`IdentidadPruebaViewModel.perfil`, filtro equivalente sin `participaciones`:

~~~kotlin
val historial = (resultado as? Resultado.Exito)?.datos.orEmpty()
    .filter { it.esOrganizador == true || it.estadoParticipacion != null }
~~~

(El servidor ya filtra por actor; el filtro solo protege.) Nota preexistente: si `observarMisLobbies()` falla, hoy el perfil muestra «sin historial» en lugar de un error. A debe decidir si expone `PerfilUiState.Error`.

`PerfilScreen.LobbyHistorial(lobby: ResumenLobby, usuarioId)`:
- `estado` usa `lobby.estado` con el mismo `when`.
- `rol`: `lobby.esOrganizador == true` → «Organizaste»; si no, el `when (lobby.estadoParticipacion)` actual.
- **«Asististe» no puede derivarse**, porque `get-mis-lobbies` no trae check-in propio. Esa rama debe eliminarse o quedar condicionada a un dato real. No hay que inventarla.
- `PerfilScreen.kt:506` (`perfilPreview`) construye el historial desde `FakeData.lobbies`. A debe usar `ResumenLobby` de preview o un adaptador local.

### 3.5 Otros consumidores

- `CrearLobbyViewModel` usa `observarCategorias()`. Su firma no cambia y puede servirse con `listarCategorias()`.
- Detalle, Check-in y Moderación usan `observarLobby`/`obtenerLobby`. Los adapta C (detalle-handoff.md) con `aResultadoDetalle()`.
- No se pudo conectar ningún consumidor antes de la activación. Todos reciben `LobbiesRepository`, que sigue devolviendo `Lobby`, y la activación corresponde a A.

## 4. Brechas detectadas en OpenAPI 0.3.0

| Ruta / esquema | Campo | Evidencia | Decisión en Android |
| --- | --- | --- | --- |
| `get-lobbies-categoria` / `LobbyCategoria` | `estado`, falta `visibilidad` | La descripción dice «Excluir privados, pendientes y llenos», pero el ejemplo trae `estado: PENDIENTE_MODERACION`. El esquema no incluye `visibilidad`, así que el cliente no puede verificar privacidad | Se mapea tal cual y **no** se usa para Explorar |
| `get-lobby` / `LobbyDetalle` | `direccion`, `referencia` | Son requeridos y `string` no anulable, pero `CrearLobby`/`ActualizarLobby` los aceptan `nullable: true` | El mapper conserva `null` sin rellenarlo |
| `get-lobby` / `LobbyDetalle` | `codigoInvitacion` | No existe en la proyección, tampoco para el organizador | Limitación ya documentada en la guía (C3) |
| `get-mis-lobbies` / `MisLobby` | ubicación, check-in propio | No aparecen en el esquema | «Ubicación no disponible» y sin «Asististe» en la ruta remota |
| `Lobby*` / `zonaId` | enum `America/La_Paz` | El dominio admite cualquier `ZoneId` | Se acepta cualquier zona válida y se rechaza una inválida |
| Ejemplos de OpenAPI | `latitud: 0`, `longitud: 0` | Son valores ficticios del ejemplo | (0,0) del servidor se trata como coordenada real; Android nunca la genera |
| GET sin envelope (401/403/500 del gateway) | cuerpo | El formato «no verificado» según OpenAPI | `GATEWAY` con mensaje genérico |

No se ejecutó ninguna llamada contra la nube. Toda la verificación usa MockWebServer con un token ficticio.

## 5. Pruebas

`gradlew.bat :app:assembleDebug :app:testDebugUnitTest`

- `data/remote/vamospues/lobbies/read/LobbyLecturasRemotasTest` (19): rutas y query exactos con Bearer ficticio, lista vacía, bandera 0/1, proyecciones incompletas, conteo fuera de rango, roles de mis lobbies, 404 `LOBBY_NOT_FOUND` frente a `USER_NOT_FOUND`/gateway/403/IO, código o estado inesperado y JSON inválido.
- `data/remote/vamospues/categorias/CategoriasRemoteTest` (2): rutas y cuerpos de crear/actualizar/eliminar; 400/404/409 (`ALREADY_EXISTS`, `HAS_DEPENDENCIES`).
- `ui/screens/explorar/ExplorarRemotoTest` (7) y `ui/screens/mislobbies/MisLobbiesRemotoTest` (5): adaptadores puros.
- `ui/screens/mislobbies/MisLobbiesScreenTest` (3, preexistente): sin cambios y en verde.
