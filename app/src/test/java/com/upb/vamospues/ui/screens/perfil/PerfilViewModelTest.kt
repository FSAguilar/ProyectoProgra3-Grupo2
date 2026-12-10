package com.upb.vamospues.ui.screens.perfil

import com.upb.vamospues.data.lobbies.IdentidadLocal
import com.upb.vamospues.data.lobbies.LobbiesRepository
import com.upb.vamospues.data.lobbies.PublicacionPendiente
import com.upb.vamospues.data.lobbies.SolicitudCrearLobby
import com.upb.vamospues.model.Categoria
import com.upb.vamospues.model.DetalleLobbyRemoto
import com.upb.vamospues.model.ResumenLobby
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.enums.EstadoParticipacion
import com.upb.vamospues.model.estado.Activo
import com.upb.vamospues.model.estado.EstadoLobby
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime

@OptIn(ExperimentalCoroutinesApi::class)
class PerfilViewModelTest {
    private val dispatcher = UnconfinedTestDispatcher()
    private val ana = Usuario("uid-ana", "Ana", "ana@example.test")
    private val bruno = Usuario("uid-bruno", "Bruno", "bruno@example.test")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun sinIdentidadMuestraCargandoYConIdentidadSoloSuHistorial() = runTest(dispatcher) {
        val identidad = FakeIdentidad(null)
        val repo = FakeLobbies()
        val vm = PerfilViewModel(identidad, repo)
        backgroundScope.launch { vm.perfil.collect {} }
        assertEquals(PerfilUiState.Cargando, vm.perfil.value)

        repo.misLobbies.value = Resultado.Exito(
            listOf(
                resumen("organiza", consulta = ana.id, organiza = true),
                resumen("participa", consulta = ana.id, participacion = EstadoParticipacion.CONFIRMADA),
                resumen("ajeno", consulta = ana.id),
                resumen("de-otra-cuenta", consulta = bruno.id, organiza = true),
            ),
        )
        identidad.usuario.value = ana
        val contenido = vm.perfil.value as PerfilUiState.Contenido
        assertEquals(ana.id, contenido.usuario.id)
        assertEquals(listOf("organiza", "participa"), contenido.historial.map { it.id })
    }

    @Test
    fun alCambiarDeCuentaNoQuedaHistorialDeLaAnterior() = runTest(dispatcher) {
        val identidad = FakeIdentidad(ana)
        val repo = FakeLobbies()
        repo.misLobbies.value = Resultado.Exito(listOf(resumen("de-ana", consulta = ana.id, organiza = true)))
        val vm = PerfilViewModel(identidad, repo)
        backgroundScope.launch { vm.perfil.collect {} }
        assertEquals(listOf("de-ana"), (vm.perfil.value as PerfilUiState.Contenido).historial.map { it.id })

        // Logout: sin identidad no se muestra nada de la cuenta anterior.
        identidad.usuario.value = null
        assertEquals(PerfilUiState.Cargando, vm.perfil.value)

        // Entra otra cuenta y el repositorio aún devuelve datos tardíos de la anterior.
        identidad.usuario.value = bruno
        val contenido = vm.perfil.value as PerfilUiState.Contenido
        assertEquals(bruno.id, contenido.usuario.id)
        assertTrue(contenido.historial.isEmpty())
    }

    @Test
    fun errorYReintentoVuelvenAConsultar() = runTest(dispatcher) {
        val repo = FakeLobbies()
        repo.misLobbies.value = Resultado.Error("Sin conexión")
        val vm = PerfilViewModel(FakeIdentidad(ana), repo)
        backgroundScope.launch { vm.perfil.collect {} }
        assertEquals(PerfilUiState.Error, vm.perfil.value)
        val consultas = repo.suscripciones

        repo.misLobbies.value = Resultado.Exito(emptyList())
        vm.reintentar()
        assertTrue(repo.suscripciones > consultas)
        assertTrue((vm.perfil.value as PerfilUiState.Contenido).sinHistorial)
    }

    @Test
    fun invitacionInformaElResultadoYEvitaDobleEnvio() = runTest(dispatcher) {
        val repo = FakeLobbies()
        val vm = PerfilViewModel(FakeIdentidad(ana), repo)
        val respuesta = CompletableDeferred<Resultado<EstadoParticipacion>>()
        repo.respuestaParticipar = respuesta

        vm.usarInvitacion("lobby-1", "CODIGO")
        assertTrue(vm.invitacionEnCurso.value)
        vm.usarInvitacion("lobby-1", "CODIGO")
        assertEquals(1, repo.participaciones.size)
        assertEquals("lobby-1" to "CODIGO", repo.participaciones.single())

        respuesta.complete(Resultado.Exito(EstadoParticipacion.PENDIENTE))
        assertFalse(vm.invitacionEnCurso.value)
        assertEquals("Solicitud pendiente de aprobación. Puedes verla en Mis lobbies.", vm.mensaje.value)
    }

    @Test
    fun cambiarDeCuentaDescartaLaInvitacionEnCursoYSuMensaje() = runTest(dispatcher) {
        val identidad = FakeIdentidad(ana)
        val repo = FakeLobbies()
        val vm = PerfilViewModel(identidad, repo)
        val respuesta = CompletableDeferred<Resultado<EstadoParticipacion>>()
        repo.respuestaParticipar = respuesta

        vm.usarInvitacion("lobby-1", "CODIGO")
        identidad.usuario.value = bruno
        respuesta.complete(Resultado.Exito(EstadoParticipacion.CONFIRMADA))
        assertNull(vm.mensaje.value)
        assertFalse(vm.invitacionEnCurso.value)
    }

    @Test
    fun sinSesionNoSeEnviaInvitacion() = runTest(dispatcher) {
        val repo = FakeLobbies()
        val vm = PerfilViewModel(FakeIdentidad(null), repo)
        vm.usarInvitacion("lobby-1", "CODIGO")
        assertTrue(repo.participaciones.isEmpty())
    }

    private fun resumen(
        id: String,
        consulta: String,
        organiza: Boolean? = null,
        participacion: EstadoParticipacion? = null,
    ) = ResumenLobby(
        id = id,
        titulo = id,
        descripcion = "",
        fechaHora = LocalDateTime.of(2027, 1, 30, 18, 0),
        cupoMaximo = 6,
        estado = Activo(),
        esOrganizador = organiza,
        estadoParticipacion = participacion,
        usuarioIdConsulta = consulta,
    )
}

private class FakeIdentidad(inicial: Usuario?) : IdentidadLocal {
    val usuario = MutableStateFlow(inicial)
    override fun observarUsuarioActual(): Flow<Usuario?> = usuario
    override suspend fun obtenerUsuarioActual(): Usuario? = usuario.value
}

private class FakeLobbies : LobbiesRepository {
    val misLobbies = MutableStateFlow<Resultado<List<ResumenLobby>>>(Resultado.Exito(emptyList()))
    var suscripciones = 0
    val participaciones = mutableListOf<Pair<String, String?>>()
    var respuestaParticipar = CompletableDeferred(Resultado.Exito(EstadoParticipacion.CONFIRMADA) as Resultado<EstadoParticipacion>)

    override fun observarMisLobbies(): Flow<Resultado<List<ResumenLobby>>> = flow {
        suscripciones++
        misLobbies.collect { emit(it) }
    }

    override suspend fun participar(lobbyId: String, codigoInvitacion: String?): Resultado<EstadoParticipacion> {
        participaciones += lobbyId to codigoInvitacion
        return respuestaParticipar.await()
    }

    override fun observarPublicosActivos(): Flow<Resultado<List<ResumenLobby>>> = error("no usado")
    override fun observarLobby(lobbyId: String): Flow<Resultado<DetalleLobbyRemoto?>> = error("no usado")
    override suspend fun obtenerLobby(lobbyId: String): Resultado<DetalleLobbyRemoto?> = error("no usado")
    override fun observarCategorias(): Flow<Resultado<List<Categoria>>> = error("no usado")
    override suspend fun crearLobby(solicitud: SolicitudCrearLobby): Resultado<String> = error("no usado")
    override fun observarPendientesRevision(): Flow<Resultado<List<PublicacionPendiente>>> = error("no usado")
    override suspend fun revisarLobby(lobbyId: String, aprobar: Boolean): Resultado<EstadoLobby> = error("no usado")
    override suspend fun actualizarLobby(lobbyId: String, solicitud: SolicitudCrearLobby): Resultado<Unit> =
        error("no usado")
    override suspend fun eliminarLobby(lobbyId: String): Resultado<Unit> = error("no usado")
    override suspend fun cancelarParticipacion(lobbyId: String): Resultado<EstadoParticipacion> = error("no usado")
    override suspend fun resolverSolicitud(
        lobbyId: String,
        participanteId: String,
        aprobar: Boolean,
    ): Resultado<EstadoParticipacion> = error("no usado")
}
