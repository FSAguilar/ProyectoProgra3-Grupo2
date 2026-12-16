package com.upb.vamospues.data.chat

import com.google.gson.JsonParser
import com.upb.vamospues.data.auth.AuthRepository
import com.upb.vamospues.data.auth.CoordinadorSesion
import com.upb.vamospues.data.auth.PerfilPrivado
import com.upb.vamospues.data.auth.PerfilRemoto
import com.upb.vamospues.data.auth.ProveedorIdToken
import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.data.remote.vamospues.chat.ChatRemoteDataSource
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.RolUsuario
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteChatRepositoryTest {
    @get:Rule val servidor = MockWebServer()
    private val identidad = UsuarioAutenticado("uid", "persona@example.test")
    private val auth = AuthFalso(identidad)
    private val perfil = object : PerfilRemoto {
        override suspend fun obtenerMiPerfil(identidad: UsuarioAutenticado) = Resultado.Exito(
            PerfilPrivado(identidad.uid, "Persona", identidad.email, 0, EstadoCuenta.ACTIVA, RolUsuario.USUARIO),
        )
        override suspend fun crearMiPerfil(identidad: UsuarioAutenticado, nombre: String) = Resultado.Error("Sin uso")
        override suspend fun actualizarMiPerfil(identidad: UsuarioAutenticado, nombre: String) = Resultado.Error("Sin uso")
    }

    @Test
    fun transportaContratoYConvierteFechasYCursores() = runTest {
        val repo = repositorio(CoordinadorSesion(auth, perfil, backgroundScope))
        runCurrent()
        servir(200, "OK", jsonPagina())
        val cursor = CursorChat(Instant.parse("2026-12-15T16:00:00Z"), "cursor")
        val result = repo.obtener(identidad, "lobby", antes = cursor)
        val mensaje = ((result as Resultado.Exito).datos as RespuestaChat.Datos).valor.mensajes.single()
        assertEquals("uid", mensaje.autorId)
        assertEquals(Instant.parse("2026-12-15T16:00:00.001Z"), mensaje.fechaHora)
        val solicitud = servidor.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("POST", solicitud.method)
        assertEquals("/v2/functions/vp2-get-mensajes", solicitud.path)
        assertEquals(null, solicitud.getHeader("Authorization"))
        val json = JsonParser.parseString(solicitud.body.readUtf8()).asJsonObject
        assertEquals("token-sintetico", json.get("firebaseToken").asString)
        val datos = json.getAsJsonObject("datos")
        assertEquals("lobby", datos.get("lobbyId").asString)
        assertEquals("2026-12-15T16:00:00.000Z", datos.getAsJsonObject("antes").get("fechaHora").asString)
        assertTrue(!datos.has("despues"))

        servir(201, "CREATED", jsonMensaje())
        assertTrue(repo.enviar(identidad, "lobby", "m", "Hola") is Resultado.Exito)
        val envio = servidor.takeRequest(2, TimeUnit.SECONDS)!!
        assertEquals("/v2/functions/vp2-enviar-mensaje", envio.path)
        assertEquals(setOf("lobbyId", "mensajeId", "texto"),
            JsonParser.parseString(envio.body.readUtf8()).asJsonObject.getAsJsonObject("datos").keySet())
    }

    @Test
    fun identificaRevocacionYRechazaFechasYLobbiesInvalidos() = runTest {
        val repo = repositorio(CoordinadorSesion(auth, perfil, backgroundScope))
        runCurrent()
        servir(403, "FORBIDDEN")
        assertEquals(Resultado.Exito(RespuestaChat.SinAcceso), repo.obtener(identidad, "lobby"))
        servir(403, "CHAT_READ_ONLY")
        assertEquals(Resultado.Exito(RespuestaChat.Revalidar), repo.enviar(identidad, "lobby", "m", "Hola"))
        servir(429, "RATE_LIMITED")
        assertTrue(repo.enviar(identidad, "lobby", "m", "Hola") is Resultado.Error)
        servir(503, "SERVICE_UNAVAILABLE")
        assertTrue(repo.obtener(identidad, "lobby") is Resultado.Error)
        servir(200, "OK", jsonPagina(fecha = "inválida"))
        assertTrue(repo.obtener(identidad, "lobby") is Resultado.Error)
        servir(200, "OK", jsonPagina(lobby = "ajeno"))
        assertTrue(repo.obtener(identidad, "lobby") is Resultado.Error)
        auth.activa.value = UsuarioAutenticado("otra", "otra@example.test")
        runCurrent()
        assertEquals(Resultado.Exito(RespuestaChat.SinAcceso), repo.obtener(identidad, "lobby"))
        assertEquals(6, servidor.requestCount)
    }

    @Test
    fun cancelarUnaSolicitudNoSeConvierteEnError() = runTest {
        val repo = repositorio(CoordinadorSesion(auth, perfil, backgroundScope))
        runCurrent()
        servidor.enqueue(MockResponse().setSocketPolicy(SocketPolicy.NO_RESPONSE))
        val operacion = async { repo.obtener(identidad, "lobby") }
        runCurrent()
        assertTrue(servidor.takeRequest(2, TimeUnit.SECONDS) != null)
        operacion.cancelAndJoin()
        assertTrue(operacion.isCancelled)
    }

    private fun repositorio(coordinador: CoordinadorSesion): ChatRepository {
        val retrofit = RetrofitClient.crearVamosPuesAutenticado(baseUrl = servidor.url("/v2/"))
        return RemoteChatRepository(
            ChatRemoteDataSource.crear(ProveedorIdToken { Resultado.Exito("token-sintetico") }, retrofit),
            auth, coordinador,
        )
    }

    private fun servir(status: Int, code: String, payload: String = "null") {
        val success = status in 200..299
        servidor.enqueue(MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json")
            .setBody("""{"data":{"success":$success,"code":"$code","message":"Prueba","payload":$payload}}"""))
    }

    private fun jsonMensaje(fecha: String = "2026-12-15T16:00:00.001Z", lobby: String = "lobby") =
        """{"id":"m","lobbyId":"$lobby","autorId":"uid","nombreAutor":"Persona","texto":"Hola","fechaHora":"$fecha"}"""

    private fun jsonPagina(fecha: String = "2026-12-15T16:00:00.001Z", lobby: String = "lobby"): String {
        val cursor = """{"fechaHora":"$fecha","id":"m"}"""
        return """{"acceso":"ACTIVO","tituloLobby":"Evento","confirmados":1,"minimoConfirmados":1,
            "mensajes":[${jsonMensaje(fecha, lobby)}],"cursorAnterior":$cursor,"cursorNuevo":$cursor,"hayMas":false}"""
    }

    private class AuthFalso(identidad: UsuarioAutenticado) : AuthRepository {
        val activa = MutableStateFlow<UsuarioAutenticado?>(identidad)
        override fun observarSesion() = activa
        override suspend fun obtenerUsuarioActual() = activa.value
        override suspend fun iniciarSesion(email: String, contrasena: String) = Resultado.Error("Sin uso")
        override suspend fun registrar(email: String, contrasena: String) = Resultado.Error("Sin uso")
        override suspend fun recuperarContrasena(email: String) = Resultado.Error("Sin uso")
        override suspend fun comprobarCorreo(identidad: UsuarioAutenticado, recargar: Boolean) = Resultado.Exito(true)
        override suspend fun enviarVerificacion(identidad: UsuarioAutenticado) = Resultado.Error("Sin uso")
        override suspend fun cerrarSesion(): Resultado<Unit> {
            activa.value = null
            return Resultado.Exito(Unit)
        }
    }
}
