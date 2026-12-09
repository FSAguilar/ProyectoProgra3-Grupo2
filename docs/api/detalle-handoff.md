# Handoff de Detalle, Comandos y Moderación Remota (Persona C → Persona A)

Este documento especifica los componentes, mappers de UI y firmas preparadas durante la implementación de P-09C.1 y P-09C.2 para la activación global en `RemoteLobbyRepository` (P-09A.4).

---

## 1. Ensamblador de Detalle Remoto

- **Ubicación:** `data/remote/vamospues/lobbies/write/DetalleLobbyEnsamblador.kt`
- **Responsabilidad:** Compone los datos de detalle combinando las cuatro consultas de la API:
  - `get-lobby(id, usuarioId)`
  - `get-categoria(categoriaId)` (si falta el nombre de la categoría en el resumen)
  - `get-usuario(organizadorId)` (si no viene enriquecido en la respuesta base)
  - `get-participaciones(lobbyId, usuarioId)` (autorizadas para organizador o participantes confirmados)
- **Cálculo de Cupos y Datos Independientes:** Utiliza el conteo total independiente `participantesConfirmados` entregado por el servidor en `ResumenLobby` (evita depender del listado de participantes visibles para contar cupos). No inventa datos no retornados por la API.

---

## 2. Helpers de UI para `DetalleLobbyRemoto`

- **Ubicación:** `ui/screens/detalle/DetalleRemotoUiMappers.kt`
- **Firmas preparadas para sustitución en `DetalleViewModel`:**
  - `detalleLobbyUi(detalle: DetalleLobbyRemoto, nombreUsuarioActual: String, hoy: LocalDate): DetalleLobbyUi`
  - `accionPorDefecto(detalle: DetalleLobbyRemoto, usuarioId: String): AccionDetalle`
  - `validarElegibilidadAccion(detalle: DetalleLobbyRemoto, usuarioId: String, usuarioActivo: Boolean, fechaActual: LocalDate): String?`
- **Reglas Mapeadas:**
  - `karmaOrganizador`: Se setea en 0 (la API no retorna reputación de organizadores en `get-lobby`).
  - `nombreLugar`: Si está ausente en la respuesta, se muestra "Ubicación no disponible".
  - `AccionDetalle`: Evalúa `PendienteModeracion` (`EN_REVISION`), `Bloqueado` (`BLOQUEADO`), `Finalizado` (`FINALIZADO`), `EnProceso` (`EN_PROCESO`), `Lleno` (`CHECK_IN` si confirmado / `CUPO_LLENO`), y `Activo` (`PENDIENTE`, `CHECK_IN`, `SOLICITAR` o `UNIRME`).

---

## 3. Comandos de Lobbies y Moderación

- **`RemoteLobbyComandos`** (`data/remote/vamospues/lobbies/write/RemoteLobbyComandos.kt`):
  - `crearLobby(organizadorId, solicitud)`: Envía `CrearLobbyDto` con fecha local `uuuu-MM-dd'T'HH:mm:ss` en `America/La_Paz`. Retorna el ID asignado por la nube.
  - `actualizarLobby(lobbyId, usuarioId, solicitud)`: Envía `ActualizarLobbyDto`. Retorna `Unit`.
  - `eliminarLobby(lobbyId, usuarioId)`: Envía POST con `{}`. Retorna `Unit`.
- **Tratamiento de `HAS_DEPENDENCIES` (409):** `eliminarLobby` pasa directamente el error de negocio 409 cuando existen participaciones confirmadas. No simula borrados en cascada ni altera las dependencias locales.
- **`RemoteModeracionComandos`** (`data/remote/vamospues/moderacion/RemoteModeracionComandos.kt`):
  - `listarPendientes(usuarioId)`: Consume `get-lobbies-pendientes` para revisores autorizados.
  - `revisarLobby(lobbyId, usuarioId, aprobar)`: Envía `DecisionDto(aprobar)`. Transiciona el estado del lobby a `ACTIVO` o `BLOQUEADO`.

---

## 4. Limitaciones Conocidas de la API (Instrucciones para A)

1. **Invitación Privada (`codigoInvitacion`):**
   - El servidor Edge Function no retorna `codigoInvitacion` al organizador en la proyección `get-lobby`.
   - **Indicación para A:** No generar códigos de invitación locales inventados ni saltar restricciones de visibilidad. En `DetalleGraph.kt`, mostrar el código únicamente si la API lo incluye o indicar la limitación en la UI.
2. **Ubicación en Listados Parciales:**
   - La API no incluye ubicación en `get-mis-lobbies`.
   - **Indicación para A:** Mostrar "Ubicación no disponible" cuando las coordenadas/lugar no están presentes, sin inventar coordenadas `(0, 0)`.
3. **Moderación de Lobbies Pendientes Ajenos:**
   - Consultar `get-lobby` sobre un lobby ajeno en estado `PENDIENTE_MODERACION` devuelve 404 `LOBBY_NOT_FOUND`.
   - **Indicación para A:** La revisión de moderadores debe realizarse exclusivamente desde la lista de pendientes devuelta por `get-lobbies-pendientes` (`listarPendientes`). Si `obtenerLobby` devuelve 404, no intentar recuperar el lobby por endpoints administrativos para mostrarlo en el detalle.
4. **Validaciones de Check-In:**
   - El check-in requiere que el usuario esté confirmado y sea el día del evento (`esDiaDelEvento`). El escaneo real de QR permanece como simulación de interfaz.
