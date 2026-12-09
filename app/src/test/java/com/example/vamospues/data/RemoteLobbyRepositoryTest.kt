package com.example.vamospues.data

import androidx.lifecycle.viewModelScope
import com.example.vamospues.data.lobbies.IdentidadLocal
import com.example.vamospues.data.lobbies.LobbiesRepository
import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.data.remote.vamospues.common.VamosPuesCredentialProvider
import com.example.vamospues.data.remote.vamospues.categorias.CategoriasApiService
import com.example.vamospues.data.remote.vamospues.categorias.CategoriasRemoteDataSource
import com.example.vamospues.data.remote.vamospues.lobbies.read.LobbiesLecturaApiService
import com.example.vamospues.data.remote.vamospues.lobbies.read.LobbiesLecturaRemoteDataSource
import com.example.vamospues.data.remote.vamospues.lobbies.read.LobbyLecturasRemotas
import com.example.vamospues.data.remote.vamospues.lobbies.write.DetalleLobbyEnsamblador
import com.example.vamospues.data.remote.vamospues.lobbies.write.LobbiesWriteApiService
import com.example.vamospues.data.remote.vamospues.lobbies.write.LobbiesWriteRemoteDataSource
import com.example.vamospues.data.remote.vamospues.lobbies.write.RemoteLobbyComandos
import com.example.vamospues.data.remote.vamospues.moderacion.ModeracionApiService
import com.example.vamospues.data.remote.vamospues.moderacion.ModeracionRemoteDataSource
import com.example.vamospues.data.remote.vamospues.moderacion.RemoteModeracionComandos
import com.example.vamospues.data.remote.vamospues.participaciones.ParticipacionComandosRemotos
import com.example.vamospues.data.remote.vamospues.participaciones.ParticipacionesApiService
import com.example.vamospues.data.remote.vamospues.participaciones.ParticipacionesRemoteDataSource
import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.ResumenLobby
import com.example.vamospues.model.Usuario
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.ui.screens.detalle.DetalleUiState
import com.example.vamospues.ui.screens.detalle.DetalleViewModel
import com.example.vamospues.ui.screens.detalle.EventoDetalle
import com.example.vamospues.util.Resultado
import java.time.Clock
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RemoteLobbyRepositoryTest {
    @get:Rule
    val server = MockWebServer()

    private val actor = MutableStateFlow<Usuario?>(null)
    private val identidad = object : IdentidadLocal {
        override fun observarUsuarioActual() = actor
        override suspend fun obtenerUsuarioActual() = actor.value
    }
    private val repository by lazy { crearRepositorio { "credencial-ficticia" } }

    private fun crearRepositorio(credencial: VamosPuesCredentialProvider): RemoteLobbyRepository {
        val retrofit = RetrofitClient.crearVamosPues(server.url("/v2/"), credencial)
        val lecturas = LobbyLecturasRemotas(
            CategoriasRemoteDataSource(retrofit.create(CategoriasApiService::class.java)),
            LobbiesLecturaRemoteDataSource(retrofit.create(LobbiesLecturaApiService::class.java)),
        )
        val participaciones = ParticipacionComandosRemotos(
            ParticipacionesRemoteDataSource(retrofit.create(ParticipacionesApiService::class.java)),
        )
        return RemoteLobbyRepository(
            identidad = identidad,
            lecturas = lecturas,
            lobbies = RemoteLobbyComandos(LobbiesWriteRemoteDataSource(retrofit.create(LobbiesWriteApiService::class.java))),
            moderacion = RemoteModeracionComandos(ModeracionRemoteDataSource(retrofit.create(ModeracionApiService::class.java))),
            participaciones = participaciones,
            detalle = DetalleLobbyEnsamblador(lecturas, participaciones),
        )
    }

    @Test
    fun sinCredencialNoSaleHttpYSinConexionLasLecturasFallarSinRespaldo() = runBlocking {
        val repoSinCredencial = crearRepositorio { null }
        assertEquals(
            Resultado.Error("El acceso a VamosPues no está disponible."),
            repoSinCredencial.observarPublicosActivos().first(),
        )
        assertEquals(0, server.requestCount)

        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
        assertEquals(
            Resultado.Error("No se pudo conectar con VamosPues."),
            repository.observarPublicosActivos().first(),
        )

        server.enqueue(respuesta(200, "OK", "[]"))
        assertEquals(Resultado.Exito(emptyList<ResumenLobby>()), repository.observarPublicosActivos().first())
        assertEquals(2, server.requestCount)
    }

    @Test
    fun consultaPublicaSeRepiteAlVolverASuscribirseYPrivadaRequiereSesion() = runBlocking {
        assertEquals(Resultado.Exito(emptyList<Any>()), repository.observarMisLobbies().first())
        assertTrue(repository.obtenerLobby("lobby") is Resultado.Error)
        assertTrue(repository.participar("lobby") is Resultado.Error)
        assertEquals(0, server.requestCount)

        repeat(2) {
            server.enqueue(respuesta(200, "OK", "[]"))
            assertEquals(Resultado.Exito(emptyList<Any>()), repository.observarPublicosActivos().first())
            assertEquals("/v2/functions/get-lobbies-publicos-activos", server.takeRequest(2, TimeUnit.SECONDS)?.path)
        }
    }

    @Test
    fun soloEscrituraConfirmadaInvalidaLecturasYUnCorteNoRepitePost() = runBlocking {
        withTimeout(8_000) {
            actor.value = usuario("actor")
            server.enqueue(respuesta(200, "OK", "[]"))
            val emisiones = Channel<Resultado<*>>(Channel.UNLIMITED)
            val coleccion = launch { repository.observarPublicosActivos().collect { emisiones.send(it) } }
            assertTrue(emisiones.receive() is Resultado.Exito)
            assertEquals("GET", server.takeRequest(2, TimeUnit.SECONDS)?.method)

            server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
            assertTrue(repository.participar("lobby") is Resultado.Error)
            assertEquals("POST", server.takeRequest(2, TimeUnit.SECONDS)?.method)
            assertNull(server.takeRequest(200, TimeUnit.MILLISECONDS))

            server.enqueue(respuesta(201, "CREATED", """{"lobbyId":"lobby","usuarioId":"actor","fechaUnion":"2027-01-01T12:00:00Z","estado":"CONFIRMADA","checkInRealizado":0}"""))
            server.enqueue(respuesta(200, "OK", "[]"))
            assertEquals(Resultado.Exito(EstadoParticipacion.CONFIRMADA), repository.participar("lobby"))
            assertTrue(emisiones.receive() is Resultado.Exito)
            assertEquals("/v2/functions/crear-participacion", server.takeRequest(2, TimeUnit.SECONDS)?.path)
            assertEquals("/v2/functions/get-lobbies-publicos-activos", server.takeRequest(2, TimeUnit.SECONDS)?.path)
            coleccion.cancelAndJoin()
        }
    }

    @Test
    fun detalleMantieneAusenciaDeNegocioDistintaDeGatewayYSinFallbackAdministrativo() = runBlocking {
        actor.value = usuario("actor")
        server.enqueue(respuesta(404, "LOBBY_NOT_FOUND", "null", success = false))
        server.enqueue(MockResponse().setResponseCode(404).setBody("gateway"))
        assertEquals(Resultado.Exito<DetalleLobbyRemoto?>(null), repository.obtenerLobby("lobby"))
        assertTrue(repository.obtenerLobby("lobby") is Resultado.Error)
        repeat(2) {
            assertEquals("/v2/functions/get-lobby?id=lobby&usuarioId=actor", server.takeRequest(2, TimeUnit.SECONDS)?.path)
        }
        assertEquals(2, server.requestCount)
    }

    @Test
    fun cambiarActorEnVueloDescartaResultadoPrecedente() = runBlocking {
        withTimeout(8_000) {
            val emisiones = Channel<Resultado<*>>(Channel.UNLIMITED)
            val solicitudes = Channel<String>(Channel.UNLIMITED)
            server.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
                override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest): MockResponse {
                    val id = request.requestUrl?.queryParameter("usuarioId").orEmpty()
                    check(solicitudes.trySend(id).isSuccess)
                    val json = """[{"id":"lobby-$id","organizadorId":"$id","categoriaId":"cat","titulo":"Encuentro","descripcion":"Descripción","fechaHora":"2027-01-30T15:00:00","zonaId":"America/La_Paz","cupoMaximo":5,"tipoAcceso":"AUTOMATICO","visibilidad":"PRIVADO","nivel":"PRINCIPIANTE","estado":"ACTIVO","categoria":"Cine","organizador":"Prueba","esOrganizador":1,"estadoParticipacion":null,"participantesConfirmados":0}]"""
                    return respuesta(200, "OK", json).setBodyDelay(
                        if (id == "anterior") 400L else 0L,
                        TimeUnit.MILLISECONDS,
                    )
                }
            }
            actor.value = usuario("anterior")
            val coleccion = launch { repository.observarMisLobbies().collect { emisiones.send(it) } }
            assertEquals("anterior", solicitudes.receive())
            actor.value = usuario("actual")
            assertEquals("actual", solicitudes.receive())
            val resultado = emisiones.receive() as Resultado.Exito<*>
            val resumen = (resultado.datos as List<*>).single() as ResumenLobby
            assertEquals("lobby-actual", resumen.id)
            assertEquals("actual", resumen.usuarioIdConsulta)
            actor.value = null
            assertEquals(Resultado.Exito(emptyList<Any>()), emisiones.receive())
            coleccion.cancelAndJoin()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun detalleSoloNavegaACheckInDelLobbyYActorVigentes() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        var viewModel: DetalleViewModel? = null
        try {
            val zona = ZoneId.of("America/La_Paz")
            val clock = Clock.fixed(Instant.parse("2027-01-30T16:00:00Z"), zona)
            val resultados = MutableStateFlow<Resultado<DetalleLobbyRemoto?>>(
                Resultado.Exito(DetalleLobbyRemoto(ResumenLobby(
                    id = "lobby",
                    titulo = "Encuentro",
                    descripcion = "Descripción",
                    fechaHora = LocalDateTime.of(2027, 1, 30, 15, 0),
                    cupoMaximo = 5,
                    estado = Activo(),
                    organizadorId = "actor",
                    zona = zona,
                    participantesConfirmados = 0,
                    usuarioIdConsulta = "actor",
                ))),
            )
            val repo = object : LobbiesRepository by repository {
                override fun observarLobby(lobbyId: String) = resultados
            }
            actor.value = usuario("actor")
            val vm = DetalleViewModel(repo, identidad, clock).also { viewModel = it }
            val eventos = Channel<EventoDetalle>(Channel.UNLIMITED)
            val estados = backgroundScope.launch { vm.uiState.collect {} }
            val observador = backgroundScope.launch { vm.eventos.collect { eventos.send(it) } }

            vm.cargar("lobby")
            runCurrent()
            assertTrue(vm.uiState.value is DetalleUiState.Contenido)
            vm.ejecutarAccionPrincipal()
            runCurrent()
            assertEquals(EventoDetalle.NavegarCheckIn("lobby"), eventos.tryReceive().getOrNull())

            actor.value = usuario("otro")
            runCurrent()
            assertEquals(DetalleUiState.Cargando, vm.uiState.value)
            vm.ejecutarAccionPrincipal()
            runCurrent()
            assertNull(eventos.tryReceive().getOrNull())

            resultados.value = Resultado.Exito(null)
            runCurrent()
            assertEquals(DetalleUiState.Error(noEncontrado = true), vm.uiState.value)
            estados.cancel()
            observador.cancel()
        } finally {
            viewModel?.viewModelScope?.cancel()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    private fun usuario(id: String) = Usuario(id, id, "")

    private fun respuesta(status: Int, code: String, payload: String, success: Boolean = true) =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json")
            .setBody("""{"data":{"success":$success,"code":"$code","message":"Respuesta","payload":$payload}}""")
}
