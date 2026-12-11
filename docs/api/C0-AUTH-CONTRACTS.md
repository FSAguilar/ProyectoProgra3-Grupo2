# C0 · Contratos de autenticación, sesión y roles

## Firmas Kotlin

| Contrato | Firmas |
| --- | --- |
| `data.auth.AuthRepository` | `observarSesion(): Flow<UsuarioAutenticado?>`, `suspend obtenerUsuarioActual(): UsuarioAutenticado?`, `suspend iniciarSesion(email, contrasena): Resultado<UsuarioAutenticado>`, `suspend registrar(email, contrasena): Resultado<UsuarioAutenticado>`, `suspend recuperarContrasena(email): Resultado<Unit>`, `suspend cerrarSesion(): Resultado<Unit>` |
| `data.auth.ProveedorIdToken` | `suspend obtenerIdToken(identidad: UsuarioAutenticado): Resultado<String>` |
| `data.auth.SesionRepository : IdentidadLocal` | `estadoSesion: StateFlow<EstadoSesion>`, `suspend completarPerfil(nombre): Resultado<Unit>`, `suspend reintentar(): Resultado<Unit>`, `suspend cerrarSesion(): Resultado<Unit>` |
| `data.auth.PerfilRemoto` | `suspend obtenerMiPerfil(identidad): Resultado<PerfilPrivado?>`, `suspend crearMiPerfil(identidad, nombre): Resultado<PerfilPrivado>`, `suspend actualizarMiPerfil(identidad, nombre): Resultado<PerfilPrivado>` |
| `ui.screens.auth.AuthViewModelContract` | `formulario: StateFlow<AuthFormularioUiState>`, `sesion: StateFlow<EstadoSesion>`, `eventos: Flow<EventoAuth>` |
| Acciones de AuthViewModel | `cambiarEmail(email)`, `cambiarNombre(nombre)`, `iniciarSesion(contrasena)`, `registrar(contrasena)`, `recuperarContrasena()`, `completarPerfil()`, `reintentar()`, `cerrarSesion()` |

`AuthFormularioUiState` expone `email`, `nombre`, `enviando` y `error`. La contraseña se recibe como argumento efímero de la acción. El evento `RecuperacionSolicitada` permite mostrar un aviso genérico que evita revelar si existe una cuenta. El ViewModel emite estado y eventos. La navegación deriva de la sesión.

`EstadoSesion` tiene seis variantes. `Cargando` cubre la restauración y validación inicial, `SinSesion` representa una sesión ausente, `RequierePerfil(identidad)` permite completar el perfil y `Activa(usuario)` entrega un perfil vigente. `Restringida(estado)` permite mostrar el estado de una cuenta suspendida o baneada y ofrecer la salida. `Error(mensaje)` permite reintentar o salir. `IdentidadLocal` entrega un usuario exclusivamente en `Activa`.

La implementación de sesión comprobará el UID del perfil con la identidad vigente y descartará respuestas de generaciones anteriores, incluso al salir y volver a iniciar sesión con el mismo UID. Al cerrar la sesión invalidará la identidad de negocio de inmediato. El proveedor de token liga la obtención a la sesión vigente durante toda la operación y falla si esta cambia. Las credenciales y tokens quedan fuera de logs, preferencias, Room y estado de UI.

## Implementación C2 y conexión posterior

`FirebaseAuthRepository` implementa `AuthRepository` y `ProveedorIdToken`. Ambos se comparten desde la misma instancia. El proveedor recibe la instancia de `UsuarioAutenticado` que entregó el repositorio, ya que se usa para distinguir reingresos con el mismo UID. El mínimo local de contraseña es de seis caracteres según el manual docente. Firebase aplica la política configurada del proyecto.

`CoordinadorSesion(auth, perfiles, alcance, solicitudesActualizacion)` conserva la identidad de negocio solo después de validar el perfil privado. C5 conectará al flujo `solicitudesActualizacion` las señales de regreso a primer plano y HTTP 403 del cliente autenticado. El mismo coordinador ofrece `reintentar()` para la acción del formulario. `AuthViewModel(auth, repositorioSesion)` implementa el contrato de presentación y delega la navegación al observador del estado. Durante C2 se prueba el perfil con un fake que implementa `PerfilRemoto`.

## Autoridad y roles

| Rol con cuenta `ACTIVA` | Permisos |
| --- | --- |
| `USUARIO` | Explorar, crear, participar y gestionar recursos propios según las reglas de negocio. El organizador puede resolver solicitudes de su propio lobby. |
| `REVISOR` | Permisos de usuario y acceso a la cola de moderación y a la decisión sobre lobbies pendientes. |
| `ADMINISTRADOR` | Permisos de revisor y administración de categorías y roles por los mecanismos autorizados. |

El servidor valida rol, estado y propiedad en cada operación. El registro aprovisiona `USUARIO`, `ACTIVA` y karma `0`. La asignación de roles es administrativa y externa al formulario. Sanciones, filtros y reportes dependen de su implementación posterior. La política de autorrevisión queda por confirmar con el equipo.

`PerfilPrivado` exige `id`, `nombre`, `email`, `reputacionKarma`, `estado` y `rol` explícitos. El mapper remoto de C3 deberá rechazar omisiones, valores nulos, enum desconocido e identidad discordante. Los constructores históricos y los mappers de Room y de proyecciones públicas pueden seguir usando el valor de compatibilidad `USUARIO`. La autorización de una sesión procede únicamente del perfil privado validado. Room conserva su esquema histórico y no almacena permisos. El `nivelAcceso` de `Administrador` sigue siendo un campo del modelo histórico.

## Contrato de coordinación C1 y C3

El [OpenAPI vigente](openapi.yaml) describe las rutas vp2 y las históricas. Las incompatibilidades con el cliente Android vigente están inventariadas en el [plan de despliegue](../../backend/sqlitecloud/DEPLOY.md).

Todas las rutas vp2 exigen correo verificado en Firebase y usan POST HTTPS bajo `/v2/functions/`, con cuerpo `{ "firebaseToken": "<ID_TOKEN>", "datos": {} }`. `datos` es obligatorio. El token se obtiene de forma suspendida y se entrega únicamente al origen autorizado. El servidor deriva UID y correo del token verificado. `identidad` en las firmas Kotlin vincula la solicitud local a la sesión. El cliente envía exclusivamente los datos de la tabla además del token.

| Ruta | `datos` | Respuesta |
| --- | --- | --- |
| `vp2-me` | `{}` | `200 OK` con perfil privado. `404 USER_NOT_FOUND` cuando falta el perfil. |
| `vp2-crear-mi-perfil` | `{ "nombre": "…" }` | `201 CREATED` con perfil privado o `200 OK` con el perfil existente en un reenvío idempotente. |
| `vp2-actualizar-mi-perfil` | `{ "nombre": "…" }` | `200 UPDATED` con perfil privado actualizado si la cuenta está activa. |

El envelope conserva `data.success`, `data.code`, `data.message` y `data.payload`. Solo `404 USER_NOT_FOUND` inequívoco de `vp2-me` se traduce a `Resultado.Exito(null)`. HTTP 400, 401, 403, 409, 503, errores de red, JSON inválido y cualquier otro 404 se traducen a error. Un perfil restringido válido que devuelve la lectura propia se traduce a `Restringida`. Las cuentas restringidas carecen de acceso a las operaciones protegidas. Las proyecciones públicas mantienen su contrato mínimo.
