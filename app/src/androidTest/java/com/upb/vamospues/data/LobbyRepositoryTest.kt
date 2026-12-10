package com.upb.vamospues.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.upb.vamospues.data.lobbies.AutoridadModeracionLocal
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.data.local.lobby.IdentidadLocalDao
import com.upb.vamospues.data.lobbies.SolicitudCrearLobby
import com.upb.vamospues.data.local.VamosPuesDatabase
import com.upb.vamospues.data.local.lobby.LobbyEntity
import com.upb.vamospues.data.local.lobby.ParticipacionEntity
import com.upb.vamospues.data.local.lobby.UsuarioEntity
import com.upb.vamospues.model.Ubicacion
import com.upb.vamospues.model.enums.EstadoParticipacion
import com.upb.vamospues.model.enums.NivelHabilidad
import com.upb.vamospues.model.enums.TipoAcceso
import com.upb.vamospues.model.enums.Visibilidad
import com.upb.vamospues.model.estado.Activo
import com.upb.vamospues.model.estado.Bloqueado
import com.upb.vamospues.model.estado.EnProceso
import com.upb.vamospues.model.estado.Finalizado
import com.upb.vamospues.model.estado.Lleno
import com.upb.vamospues.model.estado.PendienteModeracion
import com.upb.vamospues.util.Resultado
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LobbyRepositoryTest {

    private lateinit var context: Context
    private lateinit var db: VamosPuesDatabase
    private lateinit var identidad: IdentidadLocalDao
    private lateinit var repository: LobbyRepository

    private val zonaBolivia = ZoneId.of("America/La_Paz")
    private val relojFijo = Clock.fixed(Instant.parse("2026-12-01T14:00:00Z"), zonaBolivia)
    private val fechaFutura = LocalDateTime.of(2026, 12, 10, 19, 0)

    @Before
    fun setUp(): Unit = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, VamosPuesDatabase::class.java)
            .build()
        identidad = IdentidadLocalDao(db.usuarioDao(), usuarioInicialId = null)
        repository = LobbyRepository(
            database = db,
            identidadLocal = identidad,
            autoridadModeracion = object : AutoridadModeracionLocal {
                override fun puedeRevisar(usuario: Usuario) = usuario.id == "admin"
            },
            clock = relojFijo,
            ioDispatcher = Dispatchers.IO,
        )
        sembrarUsuariosBase()
        repository.sembrarCategoriasIniciales()
    }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun sembrarUsuariosBase() {
        db.usuarioDao().insertarTodosSiNoExisten(
            listOf(
                UsuarioEntity("admin", "Elena Admin", "admin@example.com", 500, "ACTIVA"),
                UsuarioEntity("org-1", "Lucía", "lucia@example.com", 120, "ACTIVA"),
                UsuarioEntity("user-1", "Diego", "diego@example.com", 40, "ACTIVA"),
                UsuarioEntity("user-2", "Ana", "ana@example.com", 30, "ACTIVA"),
                UsuarioEntity("user-3", "Mateo", "mateo@example.com", 20, "ACTIVA"),
                UsuarioEntity("susp-1", "Bruno", "bruno@example.com", 0, "SUSPENDIDA"),
            ),
        )
    }

    private fun solicitudBase(
        titulo: String = "Partido en Los Pinos",
        cupoMaximo: Int = 3,
        tipoAcceso: TipoAcceso = TipoAcceso.AUTOMATICO,
        visibilidad: Visibilidad = Visibilidad.PUBLICO,
    ) = SolicitudCrearLobby(
        titulo = titulo,
        descripcion = "Encuentro amistoso",
        fechaHora = fechaFutura,
        zona = zonaBolivia,
        cupoMaximo = cupoMaximo,
        tipoAcceso = tipoAcceso,
        visibilidad = visibilidad,
        categoriaId = "futbol",
        ubicacion = Ubicacion(-16.50, -68.13, "Cancha Los Pinos", "Av. Los Pinos", "Puerta 1"),
        nivel = NivelHabilidad.PRINCIPIANTE,
    )

    @Test
    fun baseVaciaNoInsertaFakeDataAutomaticamenteYSiembraCategoriasIdempotente(): Unit = runBlocking {
        val dbLimpia = Room.inMemoryDatabaseBuilder(context, VamosPuesDatabase::class.java).build()
        try {
            val repoLimpio = LobbyRepository(
                database = dbLimpia,
                identidadLocal = IdentidadLocalDao(dbLimpia.usuarioDao()),
                clock = relojFijo,
            )

            assertTrue(dbLimpia.usuarioDao().observarTodos().first().isEmpty())
            assertTrue(dbLimpia.lobbyDao().observarTodosConRelaciones().first().isEmpty())

            assertTrue(repoLimpio.sembrarCategoriasIniciales() is Resultado.Exito)
            assertTrue(repoLimpio.sembrarCategoriasIniciales() is Resultado.Exito)
            assertEquals(4, dbLimpia.categoriaDao().contar())
        } finally {
            dbLimpia.close()
        }
    }

    @Test
    fun crudIntegridadReferencialYCascadeFuncionan(): Unit = runBlocking {
        // FK inválida al insertar lobby sin usuario existente
        var falloFk = false
        try {
            db.lobbyDao().insertar(
                LobbyEntity(
                    id = "l-fk-bad",
                    organizadorId = "inexistente",
                    categoriaId = "futbol",
                    titulo = "Bad",
                    descripcion = "Bad",
                    fechaHora = "2026-12-10T18:00:00",
                    zonaId = "America/La_Paz",
                    cupoMaximo = 4,
                    tipoAcceso = "AUTOMATICO",
                    visibilidad = "PUBLICO",
                    codigoInvitacion = "",
                    nivel = "PRINCIPIANTE",
                    estado = "PENDIENTE_MODERACION",
                    latitud = -16.5,
                    longitud = -68.13,
                    nombreLugar = "Lugar",
                    direccion = "Dir",
                    referencia = "Ref",
                ),
            )
        } catch (_: SQLiteConstraintException) {
            falloFk = true
        }
        assertTrue(falloFk)

        identidad.seleccionarUsuario("org-1")
        val creado = repository.crearLobby(solicitudBase("CRUD Test", cupoMaximo = 4))
        assertTrue(creado is Resultado.Exito)
        val lobbyId = (creado as Resultado.Exito).datos

        // Nuevo lobby inicia PendienteModeracion (FiltroIA nunca autoaprueba)
        val leido = (repository.obtenerLobbyLocal(lobbyId) as Resultado.Exito).datos!!
        assertTrue(leido.estadoActual is PendienteModeracion)

        // Revisión por usuario no autorizado falla
        identidad.seleccionarUsuario("user-1")
        assertTrue(repository.revisarLobby(lobbyId, aprobar = true) is Resultado.Error)

        // Revisión por admin autorizado activa
        identidad.seleccionarUsuario("admin")
        assertTrue(repository.revisarLobby(lobbyId, aprobar = true) is Resultado.Exito)

        // Participante se une
        identidad.seleccionarUsuario("user-1")
        assertEquals(
            Resultado.Exito(EstadoParticipacion.CONFIRMADA),
            repository.unirse(lobbyId),
        )

        // Borrar usuario con participación activa falla por ForeignKey.RESTRICT
        var falloRestrict = false
        try {
            db.usuarioDao().eliminarPorId("user-1")
        } catch (_: SQLiteConstraintException) {
            falloRestrict = true
        }
        assertTrue(falloRestrict)

        // Actualizar por organizador
        identidad.seleccionarUsuario("org-1")
        assertTrue(
            repository.actualizarLobby(lobbyId, solicitudBase("CRUD Editado", cupoMaximo = 6)) is Resultado.Exito,
        )
        val editado = (repository.obtenerLobbyLocal(lobbyId) as Resultado.Exito).datos!!
        assertEquals("CRUD Editado", editado.titulo)
        assertEquals(6, editado.cupoMaximo)

        // Eliminar lobby borra participaciones en cascada
        assertTrue(repository.eliminarLobby(lobbyId) is Resultado.Exito)
        assertNull(db.lobbyDao().obtenerPorId(lobbyId))
        assertTrue(db.participacionDao().observarPorLobby(lobbyId).first().isEmpty())
    }

    @Test
    fun flowsYRoundTripDeEstadosIncluyendoTerminalesYCheckIn(): Unit = runBlocking {
        identidad.seleccionarUsuario("org-1")
        val id = (repository.crearLobby(solicitudBase("Ciclo completo", cupoMaximo = 2)) as Resultado.Exito).datos

        identidad.seleccionarUsuario("admin")
        repository.revisarLobby(id, aprobar = true)

        identidad.seleccionarUsuario("user-1")
        repository.unirse(id)
        identidad.seleccionarUsuario("user-2")
        repository.unirse(id)

        // Verificar Lleno por Flow
        val detalleLleno = (repository.observarLobby(id).first() as Resultado.Exito).datos!!
        assertTrue(detalleLleno.resumen.estado is Lleno)
        assertEquals(0, detalleLleno.resumen.cuposDisponibles())

        // Marcar check-in persistido directamente y avanzar a EnProceso -> Finalizado
        val part1 = db.participacionDao().obtener(id, "user-1")!!
        db.participacionDao().actualizar(part1.copy(checkInRealizado = true))

        identidad.seleccionarUsuario("org-1")
        assertTrue(repository.iniciarLobby(id) is Resultado.Exito)
        val enProceso = (repository.obtenerLobbyLocal(id) as Resultado.Exito).datos!!
        assertTrue(enProceso.estadoActual is EnProceso)

        assertTrue(repository.finalizarLobby(id) is Resultado.Exito)
        val finalizado = (repository.obtenerLobbyLocal(id) as Resultado.Exito).datos!!
        assertTrue(finalizado.estadoActual is Finalizado)
        assertTrue(finalizado.participaciones.first { it.participante.id == "user-1" }.checkInRealizado)

        // No acepta inscripciones en Finalizado ni editar ni cancelar
        identidad.seleccionarUsuario("user-3")
        assertTrue(repository.unirse(id) is Resultado.Error)

        // Otro lobby bloqueado conserva estado terminal
        identidad.seleccionarUsuario("org-1")
        val idBloq = (repository.crearLobby(solicitudBase("A bloquear")) as Resultado.Exito).datos
        identidad.seleccionarUsuario("admin")
        assertTrue(repository.revisarLobby(idBloq, aprobar = false) is Resultado.Exito)
        identidad.seleccionarUsuario("org-1")
        val bloqueado = (repository.obtenerLobbyLocal(idBloq) as Resultado.Exito).datos!!
        assertTrue(bloqueado.estadoActual is Bloqueado)

        val creadosOrg = (repository.observarCreados("org-1").first() as Resultado.Exito).datos
        assertEquals(2, creadosOrg.size)
        identidad.seleccionarUsuario("user-1")
        val participadosUser1 = (repository.observarParticipaciones("user-1").first() as Resultado.Exito).datos
        assertEquals(listOf(id), participadosUser1.map { it.id })
    }

    @Test
    fun solicitudesPendientesAprobacionRechazoCancelacionYTransicionLlenoActivo(): Unit = runBlocking {
        identidad.seleccionarUsuario("org-1")
        val id = (
            repository.crearLobby(
                solicitudBase(
                    titulo = "Con aprobación",
                    cupoMaximo = 1,
                    tipoAcceso = TipoAcceso.CON_APROBACION,
                ),
            ) as Resultado.Exito
            ).datos

        identidad.seleccionarUsuario("admin")
        repository.revisarLobby(id, aprobar = true)

        // Unirse directo falla porque requiere aprobación
        identidad.seleccionarUsuario("user-1")
        assertTrue(repository.unirse(id) is Resultado.Error)

        // Solicitar deja PENDIENTE sin consumir cupo
        assertEquals(
            Resultado.Exito(EstadoParticipacion.PENDIENTE),
            repository.solicitarParticipacion(id),
        )
        // Doble solicitud rechazada
        assertTrue(repository.solicitarParticipacion(id) is Resultado.Error)

        // Otro usuario también solicita mientras el cupo sigue disponible
        identidad.seleccionarUsuario("user-2")
        assertEquals(
            Resultado.Exito(EstadoParticipacion.PENDIENTE),
            repository.solicitarParticipacion(id),
        )

        val trasSolicitudes = (repository.obtenerLobbyLocal(id) as Resultado.Exito).datos!!
        assertEquals(1, trasSolicitudes.cuposDisponibles())

        // Un tercero ajeno NO puede aprobar
        identidad.seleccionarUsuario("user-3")
        assertTrue(repository.aprobarSolicitud(id, "user-1") is Resultado.Error)

        // Organizador aprueba user-1 -> llena cupo (Lleno)
        identidad.seleccionarUsuario("org-1")
        assertEquals(
            Resultado.Exito(EstadoParticipacion.CONFIRMADA),
            repository.aprobarSolicitud(id, "user-1"),
        )
        val lleno = (repository.obtenerLobbyLocal(id) as Resultado.Exito).datos!!
        assertTrue(lleno.estadoActual is Lleno)
        assertEquals(0, lleno.cuposDisponibles())

        // Aprobar user-2 cuando ya está Lleno falla, pero rechazar sí procede
        assertTrue(repository.aprobarSolicitud(id, "user-2") is Resultado.Error)
        assertEquals(
            Resultado.Exito(EstadoParticipacion.RECHAZADA),
            repository.rechazarSolicitud(id, "user-2"),
        )

        // user-2 rechazado no puede volver a solicitar
        identidad.seleccionarUsuario("user-2")
        assertTrue(repository.solicitarParticipacion(id) is Resultado.Error)

        // user-1 cancela -> vuelve de Lleno a Activo
        identidad.seleccionarUsuario("user-1")
        assertEquals(
            Resultado.Exito(EstadoParticipacion.CANCELADA),
            repository.cancelarParticipacion(id),
        )
        val reactivado = (repository.obtenerLobbyLocal(id) as Resultado.Exito).datos!!
        assertTrue(reactivado.estadoActual is Activo)
        assertEquals(1, reactivado.cuposDisponibles())
    }

    @Test
    fun ultimoCupoConcurrenteSoloPermiteUnaConfirmacion(): Unit = runBlocking {
        identidad.seleccionarUsuario("org-1")
        val id = (repository.crearLobby(solicitudBase("Concurrencia", cupoMaximo = 2)) as Resultado.Exito).datos
        identidad.seleccionarUsuario("admin")
        repository.revisarLobby(id, aprobar = true)

        // Ocupamos 1 de 2 cupos
        identidad.seleccionarUsuario("user-1")
        assertTrue(repository.unirse(id) is Resultado.Exito)

        // Dos repositorios con identidades separadas compiten por el último cupo (1 disponible)
        val id2 = IdentidadLocalDao(db.usuarioDao(), "user-2")
        val id3 = IdentidadLocalDao(db.usuarioDao(), "user-3")
        val repo2 = LobbyRepository(db, id2, clock = relojFijo, ioDispatcher = Dispatchers.IO)
        val repo3 = LobbyRepository(db, id3, clock = relojFijo, ioDispatcher = Dispatchers.IO)

        val resultados = listOf(
            async(Dispatchers.IO) { repo2.unirse(id) },
            async(Dispatchers.IO) { repo3.unirse(id) },
        ).awaitAll()

        val exitos = resultados.count { it is Resultado.Exito }
        val errores = resultados.count { it is Resultado.Error }
        assertEquals(1, exitos)
        assertEquals(1, errores)

        identidad.seleccionarUsuario("org-1")
        val lobbyFinal = (repository.obtenerLobbyLocal(id) as Resultado.Exito).datos!!
        assertTrue(lobbyFinal.estadoActual is Lleno)
        assertEquals(0, lobbyFinal.cuposDisponibles())
        assertEquals(2, lobbyFinal.participaciones.count { it.estado == EstadoParticipacion.CONFIRMADA })
    }

    @Test
    fun lobbyPrivadoNoSeRevelaSinAutorizacionYValidaCodigoInvitacion(): Unit = runBlocking {
        identidad.seleccionarUsuario("org-1")
        val idPrivado = (
            repository.crearLobby(
                solicitudBase("Privado", cupoMaximo = 4, visibilidad = Visibilidad.PRIVADO),
            ) as Resultado.Exito
            ).datos

        identidad.seleccionarUsuario("admin")
        repository.revisarLobby(idPrivado, aprobar = true)

        identidad.seleccionarUsuario("org-1")
        val vistaOrganizador = (repository.obtenerLobbyLocal(idPrivado) as Resultado.Exito).datos!!
        val codigoReal = vistaOrganizador.codigoInvitacion
        assertTrue(codigoReal.startsWith("VP-"))

        // Otro usuario no autorizado no lo ve ni en listado ni por ID
        identidad.seleccionarUsuario("user-1")
        assertNull((repository.obtenerLobbyLocal(idPrivado) as Resultado.Exito).datos)
        assertTrue((repository.observarLobbies().first() as Resultado.Exito).datos.none { it.id == idPrivado })
        assertTrue((repository.observarPublicosActivos().first() as Resultado.Exito).datos.none { it.id == idPrivado })

        // Código incorrecto o vacío rechazado
        assertTrue(repository.unirse(idPrivado, codigoInvitacion = null) is Resultado.Error)
        assertTrue(repository.unirse(idPrivado, codigoInvitacion = "INCORRECTO") is Resultado.Error)

        // Código válido permite unirse pero NO expone el código al participante
        assertEquals(
            Resultado.Exito(EstadoParticipacion.CONFIRMADA),
            repository.unirse(idPrivado, codigoInvitacion = codigoReal),
        )
        val vistaParticipante = (repository.obtenerLobbyLocal(idPrivado) as Resultado.Exito).datos!!
        assertEquals("", vistaParticipante.codigoInvitacion)
    }

    @Test
    fun laColaPrivadaRequiereAutorizacionYNoExponeLaUbicacion(): Unit = runBlocking {
        identidad.seleccionarUsuario("org-1")
        val solicitud = solicitudBase("Publicación privada", visibilidad = Visibilidad.PRIVADO)
        val id = (repository.crearLobby(solicitud) as Resultado.Exito).datos
        assertTrue(repository.observarPendientesRevision().first() is Resultado.Error)

        identidad.seleccionarUsuario("admin")
        val pendiente = (repository.observarPendientesRevision().first() as Resultado.Exito).datos.single()
        assertEquals(id, pendiente.id)
        assertEquals(solicitud.titulo, pendiente.titulo)
        assertNull((repository.obtenerLobbyLocal(id) as Resultado.Exito).datos)
        assertTrue(repository.revisarLobby(id, aprobar = true) is Resultado.Exito)
        assertTrue(repository.revisarLobby(id, aprobar = false) is Resultado.Error)
    }

    @Test
    fun categoriaConVerificacionDeEdadImpideInscribirse(): Unit = runBlocking {
        repository.sembrarCategoriasIniciales(
            listOf(com.upb.vamospues.model.Categoria("restringida", "Restringida", true)),
        )
        identidad.seleccionarUsuario("org-1")
        val solicitud = solicitudBase().copy(categoriaId = "restringida")
        val id = (repository.crearLobby(solicitud) as Resultado.Exito).datos
        identidad.seleccionarUsuario("admin")
        assertTrue(repository.revisarLobby(id, aprobar = true) is Resultado.Exito)

        identidad.seleccionarUsuario("user-1")
        assertEquals(
            Resultado.Error("Esta categoría requiere verificación de edad."),
            repository.participar(id),
        )
        assertTrue((repository.obtenerLobbyLocal(id) as Resultado.Exito).datos!!.participaciones.isEmpty())
    }

    @Test
    fun rehidrataLaZonaPersistidaDelEncuentro(): Unit = runBlocking {
        identidad.seleccionarUsuario("org-1")
        val solicitud = solicitudBase("Zona del encuentro").copy(zona = java.time.ZoneOffset.UTC)
        val id = (repository.crearLobby(solicitud) as Resultado.Exito).datos
        val lobby = (repository.obtenerLobbyLocal(id) as Resultado.Exito).datos!!
        assertEquals(solicitud.zona, lobby.zona)
        assertEquals(solicitud.fechaHora, lobby.fechaHora)
    }

    @Test
    fun usuarioSuspendidoNoPuedeCrearNiParticipar(): Unit = runBlocking {
        identidad.seleccionarUsuario("org-1")
        val id = (repository.crearLobby(solicitudBase("Cuenta")) as Resultado.Exito).datos
        identidad.seleccionarUsuario("admin")
        repository.revisarLobby(id, aprobar = true)

        identidad.seleccionarUsuario("susp-1")
        assertTrue(repository.crearLobby(solicitudBase("Suspendido")) is Resultado.Error)
        assertTrue(repository.unirse(id) is Resultado.Error)
    }

    @Test
    fun persistenciaAlCerrarReabrirCuposYAislamientoDeCaches(): Unit = runBlocking {
        val dbNombre = "test_vamospues_persistencia.db"
        context.deleteDatabase(dbNombre)
        val cacheQrDir = File(context.cacheDir, "qr_aislado_test").apply {
            deleteRecursively()
            mkdirs()
        }

        try {
            val db1 = Room.databaseBuilder(context, VamosPuesDatabase::class.java, dbNombre).build()
            val id1 = IdentidadLocalDao(db1.usuarioDao(), "org-1")
            val repo1 = LobbyRepository(db1, id1, clock = relojFijo)

            db1.usuarioDao().insertarTodosSiNoExisten(
                listOf(
                    UsuarioEntity("admin", "Admin", "admin@example.com", 100, "ACTIVA"),
                    UsuarioEntity("org-1", "Lucía", "lucia@example.com", 50, "ACTIVA"),
                    UsuarioEntity("user-1", "Diego", "diego@example.com", 10, "ACTIVA"),
                ),
            )
            repo1.sembrarCategoriasIniciales()

            val lobbyId = (
                repo1.crearLobby(solicitudBase("Persistente", cupoMaximo = 3)) as Resultado.Exito
                ).datos
            id1.seleccionarUsuario("admin")
            repo1.revisarLobby(lobbyId, aprobar = true)
            id1.seleccionarUsuario("user-1")
            repo1.unirse(lobbyId)

            val antesReinicio = (repo1.obtenerLobbyLocal(lobbyId) as Resultado.Exito).datos!!
            assertEquals(2, antesReinicio.cuposDisponibles())
            db1.close()

            // Limpiar caché externa de QR no debe afectar a vamospues.db
            File(cacheQrDir, "qr_demo.png").writeBytes(byteArrayOf(1, 2, 3))
            val qrRepo = QrRepository(cacheDir = cacheQrDir)
            assertTrue(qrRepo.limpiarCache() is Resultado.Exito)
            assertEquals(0, cacheQrDir.listFiles()?.size ?: 0)

            // Reabrir BD
            val db2 = Room.databaseBuilder(context, VamosPuesDatabase::class.java, dbNombre).build()
            try {
                val id2 = IdentidadLocalDao(db2.usuarioDao(), "org-1")
                val repo2 = LobbyRepository(db2, id2, clock = relojFijo)

                val despuesReinicio = (repo2.obtenerLobbyLocal(lobbyId) as Resultado.Exito).datos!!
                assertTrue(despuesReinicio.estadoActual is Activo)
                assertEquals(2, despuesReinicio.cuposDisponibles())
                assertEquals(1, despuesReinicio.participaciones.size)
                assertEquals("user-1", despuesReinicio.participaciones.single().participante.id)
                assertEquals(1, despuesReinicio.organizador.crea.size)
                assertNotNull(despuesReinicio.categoria)
            } finally {
                db2.close()
            }
        } finally {
            context.deleteDatabase(dbNombre)
            cacheQrDir.deleteRecursively()
        }
    }
}
