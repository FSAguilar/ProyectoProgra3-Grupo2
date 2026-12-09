package com.example.vamospues.data

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.example.vamospues.data.lobbies.AutoridadModeracionLocal
import com.example.vamospues.data.lobbies.AutoridadModeracionPorRol
import com.example.vamospues.data.lobbies.IdentidadLocal
import com.example.vamospues.data.lobbies.LobbiesRepository
import com.example.vamospues.data.lobbies.PublicacionPendiente
import com.example.vamospues.data.lobbies.SolicitudCrearLobby
import com.example.vamospues.data.local.VamosPuesDatabase
import com.example.vamospues.data.local.lobby.LobbyConRelaciones
import com.example.vamospues.data.local.lobby.LobbyEntity
import com.example.vamospues.data.local.lobby.ParticipacionEntity
import com.example.vamospues.data.mappers.CodigosEstado
import com.example.vamospues.data.mappers.aCodigo
import com.example.vamospues.data.mappers.aDominio
import com.example.vamospues.data.mappers.aEntity
import com.example.vamospues.data.mappers.codigoAEstadoCuenta
import com.example.vamospues.data.mappers.codigoAEstadoParticipacion
import com.example.vamospues.data.mappers.codigoATipoAcceso
import com.example.vamospues.data.mappers.codigoAVisibilidad
import com.example.vamospues.data.mappers.codigoAEstadoLobby
import com.example.vamospues.data.mappers.validarCoordenadas
import com.example.vamospues.model.Categoria
import com.example.vamospues.model.permiteTransicionLobby
import com.example.vamospues.model.Lobby
import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.ResumenLobby
import com.example.vamospues.data.mappers.aDetalleLocal
import com.example.vamospues.data.mappers.aResumenLocal
import com.example.vamospues.model.Usuario
import com.example.vamospues.model.enums.EstadoCuenta
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.model.estado.Bloqueado
import com.example.vamospues.model.estado.EnProceso
import com.example.vamospues.model.estado.EstadoLobby
import com.example.vamospues.model.estado.Finalizado
import com.example.vamospues.util.Resultado
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

/**
 * Repositorio permanente de dominio respaldado por [VamosPuesDatabase].
 *
 * Opera de forma transaccional sobre las tablas `usuarios`, `categorias`, `lobbies` y
 * `participaciones`, manteniendo separación total respecto de cachés externas y `FakeData`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LobbyRepository(
    private val database: VamosPuesDatabase,
    private val identidadLocal: IdentidadLocal,
    private val autoridadModeracion: AutoridadModeracionLocal = AutoridadModeracionPorRol(),
    private val clock: Clock = Clock.system(ZoneId.of(CodigosEstado.ZONA_BOLIVIA)),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : LobbiesRepository {

    private val usuarioDao = database.usuarioDao()
    private val categoriaDao = database.categoriaDao()
    private val lobbyDao = database.lobbyDao()
    private val participacionDao = database.participacionDao()

    override fun observarCategorias(): Flow<Resultado<List<Categoria>>> =
        categoriaDao.observarTodas()
            .onStart { categoriaDao.insertarTodasSiNoExisten(CATEGORIAS_INICIALES.map { it.aEntity() }) }
            .map<_, Resultado<List<Categoria>>> { lista ->
                Resultado.Exito(lista.map { it.aDominio() })
            }
            .catch { throwable ->
                if (throwable is CancellationException) throw throwable
                emit(Resultado.Error("No se pudieron cargar las categorías."))
            }

    override fun observarPendientesRevision(): Flow<Resultado<List<PublicacionPendiente>>> =
        identidadLocal.observarUsuarioActual().flatMapLatest { actor ->
            if (actor == null || actor.estado != EstadoCuenta.ACTIVA || !autoridadModeracion.puedeRevisar(actor)) {
                flowOf(Resultado.Error("No tienes autorización local para revisar lobbies."))
            } else {
                lobbyDao.observarTodosConRelaciones().map { relaciones ->
                    Resultado.Exito(
                        relaciones.asSequence()
                            .map { it.lobby }
                            .filter { it.estado == CodigosEstado.LOBBY_PENDIENTE_MODERACION }
                            .map { PublicacionPendiente(it.id, it.titulo, it.descripcion) }
                            .toList(),
                    )
                }
            }
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(Resultado.Error("No se pudieron cargar las publicaciones pendientes."))
        }

    fun observarLobbies(): Flow<Resultado<List<Lobby>>> =
        combine(
            lobbyDao.observarTodosConRelaciones(),
            identidadLocal.observarUsuarioActual(),
        ) { relaciones, actor ->
            val filtrados = relaciones.filter { esLobbyVisiblePara(it, actor) }
            Resultado.Exito(filtrados.aDominio(actor?.id)) as Resultado<List<Lobby>>
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(Resultado.Error("No se pudieron cargar los lobbies."))
        }

    override fun observarPublicosActivos(): Flow<Resultado<List<ResumenLobby>>> =
        combine(
            lobbyDao.observarPorVisibilidadYEstado(
                visibilidad = Visibilidad.PUBLICO.aCodigo(),
                estado = CodigosEstado.LOBBY_ACTIVO,
            ),
            identidadLocal.observarUsuarioActual(),
        ) { relaciones, actor ->
            Resultado.Exito(relaciones.aDominio(actor?.id).map { it.aResumenLocal() }) as Resultado<List<ResumenLobby>>
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(Resultado.Error("No se pudieron cargar los lobbies públicos activos."))
        }

    override fun observarMisLobbies(): Flow<Resultado<List<ResumenLobby>>> =
        identidadLocal.observarUsuarioActual().flatMapLatest { actor ->
            if (actor == null) {
                flowOf(Resultado.Exito(emptyList()))
            } else {
                combine(
                    lobbyDao.observarPorOrganizador(actor.id),
                    lobbyDao.observarPorParticipante(actor.id),
                ) { creados, participados ->
                    val combinados = (creados + participados).distinctBy { it.lobby.id }
                    Resultado.Exito(combinados.aDominio(actor.id).map { it.aResumenLocal(actor.id) }) as Resultado<List<ResumenLobby>>
                }
            }
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(Resultado.Error("No se pudieron cargar tus lobbies."))
        }

    fun observarCreados(usuarioId: String): Flow<Resultado<List<Lobby>>> =
        combine(
            lobbyDao.observarPorOrganizador(usuarioId),
            identidadLocal.observarUsuarioActual(),
        ) { relaciones, actor ->
            val filtrados = relaciones.filter { esLobbyVisiblePara(it, actor) }
            Resultado.Exito(filtrados.aDominio(actor?.id)) as Resultado<List<Lobby>>
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(Resultado.Error("No se pudieron cargar los lobbies creados."))
        }

    fun observarParticipaciones(usuarioId: String): Flow<Resultado<List<Lobby>>> =
        combine(
            lobbyDao.observarPorParticipante(usuarioId),
            identidadLocal.observarUsuarioActual(),
        ) { relaciones, actor ->
            val filtrados = relaciones.filter { esLobbyVisiblePara(it, actor) }
            Resultado.Exito(filtrados.aDominio(actor?.id)) as Resultado<List<Lobby>>
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(Resultado.Error("No se pudieron cargar las participaciones."))
        }

    override fun observarLobby(lobbyId: String): Flow<Resultado<DetalleLobbyRemoto?>> =
        combine(
            lobbyDao.observarPorIdConRelaciones(lobbyId),
            identidadLocal.observarUsuarioActual(),
        ) { relacion, actor ->
            val lobby = if (relacion != null && esLobbyVisiblePara(relacion, actor)) {
                relacion.aDominio(actor?.id).aDetalleLocal(actor?.id)
            } else {
                null
            }
            Resultado.Exito(lobby) as Resultado<DetalleLobbyRemoto?>
        }.catch { throwable ->
            if (throwable is CancellationException) throw throwable
            emit(Resultado.Error("No se pudo cargar el detalle del lobby."))
        }

    override suspend fun obtenerLobby(lobbyId: String): Resultado<DetalleLobbyRemoto?> =
        when (val snapshot = obtenerSnapshotLobby(lobbyId)) {
            is Resultado.Error -> snapshot
            is Resultado.Exito -> Resultado.Exito(snapshot.datos?.let { (lobby, actorId) -> lobby.aDetalleLocal(actorId) })
        }

    internal suspend fun obtenerLobbyLocal(lobbyId: String): Resultado<Lobby?> =
        when (val snapshot = obtenerSnapshotLobby(lobbyId)) {
            is Resultado.Error -> snapshot
            is Resultado.Exito -> Resultado.Exito(snapshot.datos?.first)
        }

    private suspend fun obtenerSnapshotLobby(lobbyId: String): Resultado<Pair<Lobby, String?>?> = withContext(ioDispatcher) {
        try {
            val actor = identidadLocal.obtenerUsuarioActual()
            val relacion = lobbyDao.obtenerPorIdConRelaciones(lobbyId)
            val lobby = if (relacion != null && esLobbyVisiblePara(relacion, actor)) {
                relacion.aDominio(actor?.id)
            } else {
                null
            }
            Resultado.Exito(lobby?.let { it to actor?.id })
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudo consultar el lobby.")
        } catch (_: IllegalStateException) {
            Resultado.Error("Los datos persistidos del lobby son inconsistentes.")
        } catch (_: IllegalArgumentException) {
            Resultado.Error("Los datos persistidos del lobby son inválidos.")
        }
    }

    override suspend fun crearLobby(solicitud: SolicitudCrearLobby): Resultado<String> = withContext(ioDispatcher) {
        val errorSolicitud = validarSolicitudLobby(solicitud)
        if (errorSolicitud != null) {
            return@withContext Resultado.Error(errorSolicitud)
        }

        val actor = identidadLocal.obtenerUsuarioActual()
            ?: return@withContext Resultado.Error("Debes seleccionar una identidad local válida.")
        if (actor.estado != EstadoCuenta.ACTIVA) {
            return@withContext Resultado.Error("Tu cuenta no está activa para crear lobbies.")
        }

        try {
            database.withTransaction {
                val organizador = usuarioDao.obtenerPorId(actor.id)
                    ?: return@withTransaction Resultado.Error("El usuario organizador no existe.")
                if (codigoAEstadoCuenta(organizador.estado) != EstadoCuenta.ACTIVA) {
                    return@withTransaction Resultado.Error("Tu cuenta no está activa para crear lobbies.")
                }
                if (categoriaDao.obtenerPorId(solicitud.categoriaId) == null) {
                    return@withTransaction Resultado.Error("La categoría seleccionada no existe.")
                }

                val nuevoId = UUID.randomUUID().toString()
                val codigoInvitacion = if (solicitud.visibilidad == Visibilidad.PRIVADO) {
                    generarCodigoInvitacion()
                } else {
                    ""
                }

                // Siempre inicia en PendienteModeracion; FiltroIA simulado nunca autoaprueba.
                val entidad = LobbyEntity(
                    id = nuevoId,
                    organizadorId = organizador.id,
                    categoriaId = solicitud.categoriaId,
                    titulo = solicitud.titulo.trim(),
                    descripcion = solicitud.descripcion.trim(),
                    fechaHora = solicitud.fechaHora.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                    zonaId = solicitud.zona.id,
                    cupoMaximo = solicitud.cupoMaximo,
                    tipoAcceso = solicitud.tipoAcceso.aCodigo(),
                    visibilidad = solicitud.visibilidad.aCodigo(),
                    codigoInvitacion = codigoInvitacion,
                    nivel = solicitud.nivel.aCodigo(),
                    estado = CodigosEstado.LOBBY_PENDIENTE_MODERACION,
                    latitud = solicitud.ubicacion.latitud,
                    longitud = solicitud.ubicacion.longitud,
                    nombreLugar = solicitud.ubicacion.nombreLugar.trim(),
                    direccion = solicitud.ubicacion.direccion.trim(),
                    referencia = solicitud.ubicacion.referencia.trim(),
                )
                lobbyDao.insertar(entidad)
                Resultado.Exito(nuevoId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudo guardar el lobby.")
        }
    }

    override suspend fun actualizarLobby(
        lobbyId: String,
        solicitud: SolicitudCrearLobby,
    ): Resultado<Unit> = withContext(ioDispatcher) {
        val errorSolicitud = validarSolicitudLobby(solicitud)
        if (errorSolicitud != null) {
            return@withContext Resultado.Error(errorSolicitud)
        }

        val actor = identidadLocal.obtenerUsuarioActual()
            ?: return@withContext Resultado.Error("Debes seleccionar una identidad local válida.")
        if (actor.estado != EstadoCuenta.ACTIVA) {
            return@withContext Resultado.Error("Tu cuenta no está activa para editar lobbies.")
        }

        try {
            database.withTransaction {
                val actual = lobbyDao.obtenerPorId(lobbyId)
                    ?: return@withTransaction Resultado.Error("El lobby no existe.")
                if (actual.organizadorId != actor.id) {
                    return@withTransaction Resultado.Error("Solo el organizador puede editar este lobby.")
                }
                if (actual.estado !in setOf(
                        CodigosEstado.LOBBY_PENDIENTE_MODERACION,
                        CodigosEstado.LOBBY_ACTIVO,
                        CodigosEstado.LOBBY_LLENO,
                    )
                ) {
                    return@withTransaction Resultado.Error(
                        "No se puede editar un lobby en estado ${actual.estado}.",
                    )
                }
                if (categoriaDao.obtenerPorId(solicitud.categoriaId) == null) {
                    return@withTransaction Resultado.Error("La categoría seleccionada no existe.")
                }

                val confirmadas = participacionDao.contarConfirmadas(lobbyId)
                if (solicitud.cupoMaximo < confirmadas) {
                    return@withTransaction Resultado.Error(
                        "El cupo máximo (${solicitud.cupoMaximo}) no puede ser menor a los confirmados ($confirmadas).",
                    )
                }

                val nuevoEstado = when (actual.estado) {
                    CodigosEstado.LOBBY_ACTIVO, CodigosEstado.LOBBY_LLENO ->
                        if (confirmadas == solicitud.cupoMaximo) {
                            CodigosEstado.LOBBY_LLENO
                        } else {
                            CodigosEstado.LOBBY_ACTIVO
                        }
                    else -> actual.estado
                }

                val nuevoCodigo = when (solicitud.visibilidad) {
                    Visibilidad.PUBLICO -> ""
                    Visibilidad.PRIVADO -> actual.codigoInvitacion.ifBlank { generarCodigoInvitacion() }
                }

                lobbyDao.actualizar(
                    actual.copy(
                        categoriaId = solicitud.categoriaId,
                        titulo = solicitud.titulo.trim(),
                        descripcion = solicitud.descripcion.trim(),
                        fechaHora = solicitud.fechaHora.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
                        zonaId = solicitud.zona.id,
                        cupoMaximo = solicitud.cupoMaximo,
                        tipoAcceso = solicitud.tipoAcceso.aCodigo(),
                        visibilidad = solicitud.visibilidad.aCodigo(),
                        codigoInvitacion = nuevoCodigo,
                        nivel = solicitud.nivel.aCodigo(),
                        estado = nuevoEstado,
                        latitud = solicitud.ubicacion.latitud,
                        longitud = solicitud.ubicacion.longitud,
                        nombreLugar = solicitud.ubicacion.nombreLugar.trim(),
                        direccion = solicitud.ubicacion.direccion.trim(),
                        referencia = solicitud.ubicacion.referencia.trim(),
                    ),
                )
                Resultado.Exito(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudo actualizar el lobby.")
        }
    }

    override suspend fun eliminarLobby(lobbyId: String): Resultado<Unit> = withContext(ioDispatcher) {
        val actor = identidadLocal.obtenerUsuarioActual()
            ?: return@withContext Resultado.Error("Debes seleccionar una identidad local válida.")

        try {
            database.withTransaction {
                val actual = lobbyDao.obtenerPorId(lobbyId)
                    ?: return@withTransaction Resultado.Error("El lobby no existe.")
                val autorizado = actual.organizadorId == actor.id || autoridadModeracion.puedeRevisar(actor)
                if (!autorizado) {
                    return@withTransaction Resultado.Error("No tienes permiso para eliminar este lobby.")
                }
                lobbyDao.eliminarPorId(lobbyId)
                Resultado.Exito(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudo eliminar el lobby.")
        }
    }

    override suspend fun revisarLobby(
        lobbyId: String,
        aprobar: Boolean,
    ): Resultado<EstadoLobby> = withContext(ioDispatcher) {
        val actor = identidadLocal.obtenerUsuarioActual()
            ?: return@withContext Resultado.Error("Debes seleccionar una identidad local válida.")
        if (actor.estado != EstadoCuenta.ACTIVA || !autoridadModeracion.puedeRevisar(actor)) {
            return@withContext Resultado.Error("No tienes autorización local para revisar lobbies.")
        }

        try {
            database.withTransaction {
                val actual = lobbyDao.obtenerPorId(lobbyId)
                    ?: return@withTransaction Resultado.Error("El lobby no existe.")
                val nuevoEstado: EstadoLobby = if (aprobar) Activo() else Bloqueado()
                if (actual.estado != CodigosEstado.LOBBY_PENDIENTE_MODERACION ||
                    !permiteTransicionLobby(codigoAEstadoLobby(actual.estado), nuevoEstado)
                ) {
                    return@withTransaction Resultado.Error(
                        "Solo los lobbies pendientes de moderación pueden revisarse.",
                    )
                }
                lobbyDao.actualizarEstado(lobbyId, nuevoEstado.aCodigo())
                Resultado.Exito(nuevoEstado)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudo registrar la revisión del lobby.")
        }
    }

    suspend fun iniciarLobby(lobbyId: String): Resultado<EstadoLobby> = withContext(ioDispatcher) {
        val actor = identidadLocal.obtenerUsuarioActual()
            ?: return@withContext Resultado.Error("Debes seleccionar una identidad local válida.")
        if (actor.estado != EstadoCuenta.ACTIVA) {
            return@withContext Resultado.Error("Tu cuenta no está activa.")
        }

        try {
            database.withTransaction {
                val actual = lobbyDao.obtenerPorId(lobbyId)
                    ?: return@withTransaction Resultado.Error("El lobby no existe.")
                if (actual.organizadorId != actor.id) {
                    return@withTransaction Resultado.Error("Solo el organizador puede iniciar el lobby.")
                }
                val nuevo = EnProceso()
                if (!permiteTransicionLobby(codigoAEstadoLobby(actual.estado), nuevo)) {
                    return@withTransaction Resultado.Error("El lobby no puede iniciarse desde su estado actual.")
                }
                lobbyDao.actualizarEstado(lobbyId, nuevo.aCodigo())
                Resultado.Exito(nuevo)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudo iniciar el lobby.")
        }
    }

    suspend fun finalizarLobby(lobbyId: String): Resultado<EstadoLobby> = withContext(ioDispatcher) {
        val actor = identidadLocal.obtenerUsuarioActual()
            ?: return@withContext Resultado.Error("Debes seleccionar una identidad local válida.")

        try {
            database.withTransaction {
                val actual = lobbyDao.obtenerPorId(lobbyId)
                    ?: return@withTransaction Resultado.Error("El lobby no existe.")
                if (actual.organizadorId != actor.id) {
                    return@withTransaction Resultado.Error("Solo el organizador puede finalizar el lobby.")
                }
                val nuevo = Finalizado()
                if (!permiteTransicionLobby(codigoAEstadoLobby(actual.estado), nuevo)) {
                    return@withTransaction Resultado.Error("Solo un lobby en proceso puede finalizarse.")
                }
                lobbyDao.actualizarEstado(lobbyId, nuevo.aCodigo())
                Resultado.Exito(nuevo)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudo finalizar el lobby.")
        }
    }

    suspend fun bloquearLobby(lobbyId: String): Resultado<EstadoLobby> = withContext(ioDispatcher) {
        val actor = identidadLocal.obtenerUsuarioActual()
            ?: return@withContext Resultado.Error("Debes seleccionar una identidad local válida.")
        if (actor.estado != EstadoCuenta.ACTIVA || !autoridadModeracion.puedeRevisar(actor)) {
            return@withContext Resultado.Error("No tienes autorización local para bloquear lobbies.")
        }

        try {
            database.withTransaction {
                val actual = lobbyDao.obtenerPorId(lobbyId)
                    ?: return@withTransaction Resultado.Error("El lobby no existe.")
                if (actual.estado !in setOf(
                        CodigosEstado.LOBBY_PENDIENTE_MODERACION,
                        CodigosEstado.LOBBY_ACTIVO,
                    )
                ) {
                    return@withTransaction Resultado.Error("El lobby no puede bloquearse desde su estado actual.")
                }
                val nuevo = Bloqueado()
                lobbyDao.actualizarEstado(lobbyId, nuevo.aCodigo())
                Resultado.Exito(nuevo)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudo bloquear el lobby.")
        }
    }

    suspend fun unirse(
        lobbyId: String,
        codigoInvitacion: String? = null,
    ): Resultado<EstadoParticipacion> = registrarParticipacionInterna(
        lobbyId = lobbyId,
        codigoInvitacion = codigoInvitacion,
        accesoEsperado = TipoAcceso.AUTOMATICO,
    )

    suspend fun solicitarParticipacion(
        lobbyId: String,
        codigoInvitacion: String? = null,
    ): Resultado<EstadoParticipacion> = registrarParticipacionInterna(
        lobbyId = lobbyId,
        codigoInvitacion = codigoInvitacion,
        accesoEsperado = TipoAcceso.CON_APROBACION,
    )

    override suspend fun participar(
        lobbyId: String,
        codigoInvitacion: String?,
    ): Resultado<EstadoParticipacion> = registrarParticipacionInterna(
        lobbyId = lobbyId,
        codigoInvitacion = codigoInvitacion,
        accesoEsperado = null,
    )

    private suspend fun registrarParticipacionInterna(
        lobbyId: String,
        codigoInvitacion: String?,
        accesoEsperado: TipoAcceso?,
    ): Resultado<EstadoParticipacion> = withContext(ioDispatcher) {
        val actor = identidadLocal.obtenerUsuarioActual()
            ?: return@withContext Resultado.Error("Debes seleccionar una identidad local válida.")
        if (actor.estado != EstadoCuenta.ACTIVA) {
            return@withContext Resultado.Error("Tu cuenta no está activa para participar en lobbies.")
        }

        try {
            database.withTransaction {
                val usuario = usuarioDao.obtenerPorId(actor.id)
                    ?: return@withTransaction Resultado.Error("El usuario actual no existe.")
                if (codigoAEstadoCuenta(usuario.estado) != EstadoCuenta.ACTIVA) {
                    return@withTransaction Resultado.Error("Tu cuenta no está activa para participar.")
                }

                val lobby = lobbyDao.obtenerPorId(lobbyId)
                    ?: return@withTransaction Resultado.Error("Lobby no disponible.")

                if (lobby.organizadorId == usuario.id) {
                    return@withTransaction Resultado.Error("El organizador ya forma parte de este lobby.")
                }

                val visibilidad = codigoAVisibilidad(lobby.visibilidad)
                if (visibilidad == Visibilidad.PRIVADO) {
                    val codigoIngresado = codigoInvitacion?.trim().orEmpty()
                    if (lobby.codigoInvitacion.isBlank() || codigoIngresado != lobby.codigoInvitacion) {
                        return@withTransaction Resultado.Error(
                            "Lobby no disponible o código de invitación inválido.",
                        )
                    }
                }

                if (lobby.estado != CodigosEstado.LOBBY_ACTIVO) {
                    return@withTransaction Resultado.Error(
                        "El lobby no admite inscripciones en su estado actual.",
                    )
                }

                val zona = ZoneId.of(lobby.zonaId)
                val fechaEvento = LocalDateTime.parse(lobby.fechaHora, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                val ahoraEnZona = LocalDateTime.now(clock.withZone(zona))
                if (fechaEvento.isBefore(ahoraEnZona)) {
                    return@withTransaction Resultado.Error("El evento del lobby ya pasó.")
                }

                val categoria = categoriaDao.obtenerPorId(lobby.categoriaId)
                    ?: return@withTransaction Resultado.Error("La categoría del lobby no existe.")
                if (categoria.requiereVerificacionEdad) {
                    return@withTransaction Resultado.Error("Esta categoría requiere verificación de edad.")
                }

                val tipoAcceso = codigoATipoAcceso(lobby.tipoAcceso)
                if (accesoEsperado != null && tipoAcceso != accesoEsperado) {
                    val mensaje = if (accesoEsperado == TipoAcceso.AUTOMATICO) {
                        "Este lobby requiere aprobación previa del organizador."
                    } else {
                        "Este lobby es de acceso automático."
                    }
                    return@withTransaction Resultado.Error(mensaje)
                }

                val existente = participacionDao.obtener(lobbyId, usuario.id)
                if (existente != null) {
                    when (codigoAEstadoParticipacion(existente.estado)) {
                        EstadoParticipacion.CONFIRMADA, EstadoParticipacion.PENDIENTE ->
                            return@withTransaction Resultado.Error(
                                "Ya tienes una inscripción registrada en este lobby.",
                            )
                        EstadoParticipacion.RECHAZADA ->
                            return@withTransaction Resultado.Error(
                                "Tu solicitud para este lobby fue rechazada.",
                            )
                        EstadoParticipacion.CANCELADA -> Unit
                    }
                }

                val confirmadas = participacionDao.contarConfirmadas(lobbyId)
                if (confirmadas >= lobby.cupoMaximo) {
                    lobbyDao.actualizarEstado(lobbyId, CodigosEstado.LOBBY_LLENO)
                    return@withTransaction Resultado.Error("El lobby ya no tiene cupos disponibles.")
                }

                val estadoResultante = if (tipoAcceso == TipoAcceso.AUTOMATICO) {
                    EstadoParticipacion.CONFIRMADA
                } else {
                    EstadoParticipacion.PENDIENTE
                }

                val fila = ParticipacionEntity(
                    lobbyId = lobbyId,
                    usuarioId = usuario.id,
                    fechaUnion = clock.instant().toString(),
                    estado = estadoResultante.aCodigo(),
                    checkInRealizado = false,
                )
                if (existente == null) {
                    participacionDao.insertar(fila)
                } else {
                    participacionDao.actualizar(fila)
                }

                if (estadoResultante == EstadoParticipacion.CONFIRMADA && confirmadas + 1 >= lobby.cupoMaximo) {
                    lobbyDao.actualizarEstado(lobbyId, CodigosEstado.LOBBY_LLENO)
                }

                Resultado.Exito(estadoResultante)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudo registrar la participación.")
        }
    }

    suspend fun aprobarSolicitud(
        lobbyId: String,
        participanteId: String,
    ): Resultado<EstadoParticipacion> = resolverSolicitud(
        lobbyId = lobbyId,
        participanteId = participanteId,
        aprobar = true,
    )

    suspend fun rechazarSolicitud(
        lobbyId: String,
        participanteId: String,
    ): Resultado<EstadoParticipacion> = resolverSolicitud(
        lobbyId = lobbyId,
        participanteId = participanteId,
        aprobar = false,
    )

    override suspend fun resolverSolicitud(
        lobbyId: String,
        participanteId: String,
        aprobar: Boolean,
    ): Resultado<EstadoParticipacion> = withContext(ioDispatcher) {
        val actor = identidadLocal.obtenerUsuarioActual()
            ?: return@withContext Resultado.Error("Debes seleccionar una identidad local válida.")
        if (actor.estado != EstadoCuenta.ACTIVA) {
            return@withContext Resultado.Error("Tu cuenta no está activa.")
        }

        try {
            database.withTransaction {
                val lobby = lobbyDao.obtenerPorId(lobbyId)
                    ?: return@withTransaction Resultado.Error("El lobby no existe.")
                if (lobby.organizadorId != actor.id) {
                    return@withTransaction Resultado.Error(
                        "Solo el organizador puede aprobar o rechazar solicitudes.",
                    )
                }
                val estadosPermitidos = if (aprobar) {
                    setOf(CodigosEstado.LOBBY_ACTIVO)
                } else {
                    setOf(CodigosEstado.LOBBY_ACTIVO, CodigosEstado.LOBBY_LLENO)
                }
                if (lobby.estado !in estadosPermitidos) {
                    return@withTransaction Resultado.Error(
                        "El lobby no permite resolver solicitudes en su estado actual.",
                    )
                }

                val participacion = participacionDao.obtener(lobbyId, participanteId)
                    ?: return@withTransaction Resultado.Error("La solicitud de participación no existe.")
                if (codigoAEstadoParticipacion(participacion.estado) != EstadoParticipacion.PENDIENTE) {
                    return@withTransaction Resultado.Error("Solo se pueden resolver solicitudes pendientes.")
                }

                if (aprobar) {
                    val zona = ZoneId.of(lobby.zonaId)
                    val fechaEvento = LocalDateTime.parse(lobby.fechaHora, DateTimeFormatter.ISO_LOCAL_DATE_TIME)
                    if (fechaEvento.isBefore(LocalDateTime.now(clock.withZone(zona)))) {
                        return@withTransaction Resultado.Error("El evento del lobby ya pasó.")
                    }
                    val categoria = categoriaDao.obtenerPorId(lobby.categoriaId)
                        ?: return@withTransaction Resultado.Error("La categoría del lobby no existe.")
                    if (categoria.requiereVerificacionEdad) {
                        return@withTransaction Resultado.Error("Esta categoría requiere verificación de edad.")
                    }
                    val participante = usuarioDao.obtenerPorId(participanteId)
                        ?: return@withTransaction Resultado.Error("El participante no existe.")
                    if (codigoAEstadoCuenta(participante.estado) != EstadoCuenta.ACTIVA) {
                        return@withTransaction Resultado.Error("La cuenta del participante no está activa.")
                    }
                    val confirmadas = participacionDao.contarConfirmadas(lobbyId)
                    if (confirmadas >= lobby.cupoMaximo) {
                        lobbyDao.actualizarEstado(lobbyId, CodigosEstado.LOBBY_LLENO)
                        return@withTransaction Resultado.Error("No quedan cupos disponibles en el lobby.")
                    }

                    participacionDao.actualizar(
                        participacion.copy(estado = EstadoParticipacion.CONFIRMADA.aCodigo()),
                    )
                    if (confirmadas + 1 >= lobby.cupoMaximo) {
                        lobbyDao.actualizarEstado(lobbyId, CodigosEstado.LOBBY_LLENO)
                    }
                    Resultado.Exito(EstadoParticipacion.CONFIRMADA)
                } else {
                    participacionDao.actualizar(
                        participacion.copy(estado = EstadoParticipacion.RECHAZADA.aCodigo()),
                    )
                    Resultado.Exito(EstadoParticipacion.RECHAZADA)
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudo resolver la solicitud.")
        }
    }

    override suspend fun cancelarParticipacion(lobbyId: String): Resultado<EstadoParticipacion> =
        withContext(ioDispatcher) {
            val actor = identidadLocal.obtenerUsuarioActual()
                ?: return@withContext Resultado.Error("Debes seleccionar una identidad local válida.")

            try {
                database.withTransaction {
                    val lobby = lobbyDao.obtenerPorId(lobbyId)
                        ?: return@withTransaction Resultado.Error("El lobby no existe.")
                    if (lobby.estado !in setOf(
                            CodigosEstado.LOBBY_PENDIENTE_MODERACION,
                            CodigosEstado.LOBBY_ACTIVO,
                            CodigosEstado.LOBBY_LLENO,
                        )
                    ) {
                        return@withTransaction Resultado.Error(
                            "No se puede cancelar la participación en el estado actual del lobby.",
                        )
                    }

                    val participacion = participacionDao.obtener(lobbyId, actor.id)
                        ?: return@withTransaction Resultado.Error("No tienes una participación en este lobby.")
                    val estadoActual = codigoAEstadoParticipacion(participacion.estado)
                    if (estadoActual != EstadoParticipacion.PENDIENTE &&
                        estadoActual != EstadoParticipacion.CONFIRMADA
                    ) {
                        return@withTransaction Resultado.Error("La participación ya no está activa.")
                    }

                    participacionDao.actualizar(
                        participacion.copy(estado = EstadoParticipacion.CANCELADA.aCodigo()),
                    )
                    if (estadoActual == EstadoParticipacion.CONFIRMADA &&
                        lobby.estado == CodigosEstado.LOBBY_LLENO
                    ) {
                        val confirmadasRestantes = participacionDao.contarConfirmadas(lobbyId)
                        if (confirmadasRestantes < lobby.cupoMaximo) {
                            lobbyDao.actualizarEstado(lobbyId, CodigosEstado.LOBBY_ACTIVO)
                        }
                    }

                    Resultado.Exito(EstadoParticipacion.CANCELADA)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: SQLiteException) {
                Resultado.Error("No se pudo cancelar la participación.")
            }
        }

    suspend fun sembrarCategoriasIniciales(
        categorias: List<Categoria> = CATEGORIAS_INICIALES,
    ): Resultado<Unit> = withContext(ioDispatcher) {
        try {
            categoriaDao.insertarTodasSiNoExisten(categorias.map { it.aEntity() })
            Resultado.Exito(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudieron inicializar las categorías.")
        }
    }

    /**
     * Importa un conjunto explícito de prueba o demostración de forma idempotente.
     * No se invoca automáticamente al abrir la base de datos ni como fallback en modo normal.
     */
    suspend fun importarConjuntoPrueba(
        usuarios: List<Usuario>,
        categorias: List<Categoria>,
        lobbies: List<Lobby>,
        zona: ZoneId = ZoneId.of(CodigosEstado.ZONA_BOLIVIA),
    ): Resultado<Unit> = withContext(ioDispatcher) {
        try {
            database.withTransaction {
                usuarioDao.insertarTodosSiNoExisten(usuarios.map { it.aEntity() })
                categoriaDao.insertarTodasSiNoExisten(categorias.map { it.aEntity() })
                for (lobby in lobbies) {
                    usuarioDao.insertarSiNoExiste(lobby.organizador.aEntity())
                    categoriaDao.insertarTodasSiNoExisten(listOf(lobby.categoria.aEntity()))
                    lobbyDao.insertarSiNoExiste(lobby.aEntity(zona))
                    for (participacion in lobby.participaciones) {
                        usuarioDao.insertarSiNoExiste(participacion.participante.aEntity())
                        participacionDao.insertarSiNoExiste(participacion.aEntity(lobby.id, zona))
                    }
                }
            }
            Resultado.Exito(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudo importar el conjunto de prueba.")
        }
    }

    private fun esLobbyVisiblePara(
        relacion: LobbyConRelaciones,
        actor: Usuario?,
    ): Boolean {
        val lobby = relacion.lobby
        if (actor != null && lobby.organizadorId == actor.id) return true
        val esRevisor = actor != null && autoridadModeracion.puedeRevisar(actor)
        val visibilidad = codigoAVisibilidad(lobby.visibilidad)
        return when (visibilidad) {
            Visibilidad.PUBLICO ->
                esRevisor || (
                    lobby.estado != CodigosEstado.LOBBY_PENDIENTE_MODERACION &&
                        lobby.estado != CodigosEstado.LOBBY_BLOQUEADO
                    )
            Visibilidad.PRIVADO ->
                actor != null && relacion.participaciones.any { item ->
                    item.participacion.usuarioId == actor.id &&
                        item.participacion.estado in setOf(
                            EstadoParticipacion.CONFIRMADA.aCodigo(),
                            EstadoParticipacion.PENDIENTE.aCodigo(),
                        )
                }
        }
    }

    private fun validarSolicitudLobby(solicitud: SolicitudCrearLobby): String? {
        if (solicitud.titulo.isBlank()) return "El título del lobby es obligatorio."
        if (solicitud.descripcion.isBlank()) return "La descripción del lobby es obligatoria."
        if (solicitud.cupoMaximo <= 0) return "El cupo máximo debe ser mayor a cero."
        if (solicitud.ubicacion.nombreLugar.isBlank()) return "El nombre del lugar es obligatorio."
        try {
            validarCoordenadas(solicitud.ubicacion.latitud, solicitud.ubicacion.longitud)
        } catch (e: IllegalArgumentException) {
            return e.message ?: "Coordenadas inválidas."
        }
        val ahoraEnZona = LocalDateTime.now(clock.withZone(solicitud.zona))
        if (solicitud.fechaHora.isBefore(ahoraEnZona)) {
            return "La fecha y hora del lobby debe ser futura."
        }
        return null
    }

    private fun generarCodigoInvitacion(): String =
        "VP-${UUID.randomUUID().toString().replace("-", "").take(6).uppercase()}"

    companion object {
        val CATEGORIAS_INICIALES: List<Categoria> = listOf(
            Categoria("futbol", "Fútbol", requiereVerificacionEdad = false),
            Categoria("voley", "Vóley", requiereVerificacionEdad = false),
            Categoria("cine", "Cine", requiereVerificacionEdad = false),
            Categoria("juegos", "Juegos de mesa", requiereVerificacionEdad = false),
        )
    }
}
