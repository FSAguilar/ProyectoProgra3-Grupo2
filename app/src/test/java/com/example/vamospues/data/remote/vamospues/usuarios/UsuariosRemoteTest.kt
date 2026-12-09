package com.example.vamospues.data.remote.vamospues.usuarios

import com.example.vamospues.BuildConfig
import com.example.vamospues.data.IdentidadPruebaRemota
import com.example.vamospues.data.IdentidadesDePrueba
import com.example.vamospues.data.mappers.aDominio
import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.ApiData
import com.example.vamospues.data.remote.vamospues.common.ApiEnvelope
import com.example.vamospues.model.enums.EstadoCuenta
import com.example.vamospues.util.Resultado
import com.google.gson.JsonParser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import retrofit2.Response

class UsuariosRemoteTest {
    @get:Rule
    val server = MockWebServer()

    private val service by lazy {
        RetrofitClient.crearVamosPues(server.url("/v2/")) { "token-ficticio" }
            .create(UsuariosApiService::class.java)
    }
    private val source by lazy { UsuariosRemoteDataSource(service) }
    private val identidad by lazy { IdentidadPruebaRemota(source) }

    @Test
    fun crudRespetaRutasCuerposYRespuestaSinCorreo() = runBlocking {
        server.enqueue(respuesta(200, "OK", "[]"))
        assertEquals(emptyList<UsuarioDto>(), (source.listar() as ApiCallResult.Success).data.payload)
        assertEquals("/v2/functions/get-usuarios", server.takeRequest().path)

        server.enqueue(perfil(200, "OK", "id &?"))
        val usuario = (source.obtener("id &?") as ApiCallResult.Success).data.payload!!.aDominio()
        assertEquals("id &?", usuario.id)
        assertEquals("", usuario.email)
        assertEquals(7, usuario.reputacionKarma)
        assertEquals(EstadoCuenta.ACTIVA, usuario.estado)
        val consulta = server.takeRequest()
        assertEquals("GET", consulta.method)
        assertEquals("/v2/functions/get-usuario", consulta.requestUrl?.encodedPath)
        assertEquals("id &?", consulta.requestUrl?.queryParameter("id"))

        server.enqueue(perfil(201, "CREATED"))
        assertEquals(201, source.crear(CrearUsuarioDto(ID1, "Prueba", "")).httpStatus)
        comprobarPost("/v2/functions/crear-usuario", """{"id":"$ID1","nombre":"Prueba","email":""}""")

        server.enqueue(perfil(200, "UPDATED"))
        assertEquals(200, source.actualizar(ID1, ActualizarUsuarioDto("Cambio", "ficticio@example.invalid")).httpStatus)
        comprobarPost(
            "/v2/functions/actualizar-usuario?id=$ID1",
            """{"nombre":"Cambio","email":"ficticio@example.invalid"}""",
        )

        server.enqueue(perfil(200, "DELETED"))
        assertEquals("DELETED", (source.eliminar(ID1) as ApiCallResult.Success).data.code)
        comprobarPost("/v2/functions/eliminar-usuario?id=$ID1", null)
    }

    @Test
    fun soloCreaConAccionExplicitaYReconsultaAlRecibir409() = runBlocking {
        server.enqueue(inexistente())
        assertTrue(identidad.seleccionar(1) is Resultado.Error)
        assertNull(identidad.obtenerUsuarioActual())
        assertEquals(1, server.requestCount)
        assertEquals("GET", server.takeRequest().method)

        server.enqueue(inexistente())
        server.enqueue(respuesta(409, "ALREADY_EXISTS", success = false))
        server.enqueue(perfil(200, "OK"))
        assertTrue(identidad.crearPerfil(1) is Resultado.Exito)
        assertEquals(ID1, identidad.obtenerUsuarioActual()?.id)
        assertEquals("/v2/functions/get-usuario?id=$ID1", server.takeRequest().path)
        comprobarPost(
            "/v2/functions/crear-usuario",
            """{"id":"$ID1","nombre":"Perfil de prueba 1","email":""}""",
        )
        assertEquals("/v2/functions/get-usuario?id=$ID1", server.takeRequest().path)

        identidad.salir()
        assertNull(identidad.obtenerUsuarioActual())
    }

    @Test
    fun noCreaPor403IOExceptionONotFoundDelGateway() = runBlocking {
        server.enqueue(respuesta(403, "USER_NOT_FOUND", success = false))
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
        server.enqueue(MockResponse().setResponseCode(404).setBody("not found"))
        repeat(3) {
            assertTrue(identidad.crearPerfil(1) is Resultado.Error)
            assertNull(identidad.obtenerUsuarioActual())
        }
        assertEquals(3, server.requestCount)
        repeat(3) { assertEquals("GET", server.takeRequest().method) }
    }

    @Test
    fun cambiarActorLimpiaSesionYDescartaRespuestaAnterior() = runBlocking {
        val inicio = CompletableDeferred<Unit>()
        val anterior = CompletableDeferred<Response<ApiEnvelope<UsuarioDto>>>()
        val fake = object : UsuariosApiService by service {
            override suspend fun obtener(id: String): Response<ApiEnvelope<UsuarioDto>> = when (id) {
                ID2 -> {
                    inicio.complete(Unit)
                    anterior.await()
                }
                else -> usuarioExitoso(id)
            }
        }
        val sesion = IdentidadPruebaRemota(UsuariosRemoteDataSource(fake))
        assertTrue(sesion.seleccionar(1) is Resultado.Exito)
        val pendiente = async { sesion.seleccionar(2) }
        inicio.await()
        assertNull(sesion.obtenerUsuarioActual())
        assertNull(sesion.observarUsuarioActual().value)
        assertTrue(sesion.seleccionar(1) is Resultado.Exito)
        anterior.complete(usuarioExitoso(ID2))
        pendiente.join()
        assertTrue(pendiente.isCancelled)
        assertEquals(ID1, sesion.obtenerUsuarioActual()?.id)
    }

    @Test
    fun salirDuranteLaConsultaNoReactivaSesionNiCreaPerfil() = runBlocking {
        val inicio = CompletableDeferred<Unit>()
        val anterior = CompletableDeferred<Response<ApiEnvelope<UsuarioDto>>>()
        val fake = object : UsuariosApiService by service {
            override suspend fun obtener(id: String): Response<ApiEnvelope<UsuarioDto>> {
                inicio.complete(Unit)
                return anterior.await()
            }

            override suspend fun crear(datos: CrearUsuarioDto): Response<ApiEnvelope<UsuarioDto>> =
                error("Una selección caducada no debe crear usuarios.")
        }
        val sesion = IdentidadPruebaRemota(UsuariosRemoteDataSource(fake))
        val pendiente = async { sesion.crearPerfil(1) }
        inicio.await()
        sesion.salir()
        anterior.complete(Response.error(404, body("USER_NOT_FOUND", "null", false).toResponseBody()))
        pendiente.join()
        assertTrue(pendiente.isCancelled)
        assertNull(sesion.obtenerUsuarioActual())
    }

    @Test
    fun revisorSoloDebugYPorSeleccionExplicita() = runBlocking {
        assertNull(identidad.obtenerUsuarioActual())
        assertEquals(0, server.requestCount)
        if (BuildConfig.DEBUG) {
            val id = IdentidadesDePrueba.ID_REVISOR
            server.enqueue(perfil(200, "OK", id))
            assertTrue(identidad.seleccionar(3) is Resultado.Exito)
            assertEquals(id, identidad.obtenerUsuarioActual()?.id)
            assertEquals("/v2/functions/get-usuario?id=$id", server.takeRequest().path)
        } else {
            assertTrue(identidad.seleccionar(3) is Resultado.Error)
            assertEquals(0, server.requestCount)
        }
    }

    @Test
    fun noSeleccionaUnaRespuestaConOtroIdOEstadoDeLobby() = runBlocking {
        server.enqueue(perfil(200, "OK", ID2))
        server.enqueue(perfil(200, "OK", estado = "ACTIVO"))
        repeat(2) {
            assertTrue(identidad.seleccionar(1) is Resultado.Error)
            assertNull(identidad.obtenerUsuarioActual())
        }
    }

    private fun comprobarPost(path: String, json: String?) {
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals(path, request.path)
        if (json == null) {
            assertEquals(0L, request.bodySize)
        } else {
            assertEquals(JsonParser.parseString(json), JsonParser.parseString(request.body.readUtf8()))
        }
    }

    private fun usuarioExitoso(id: String): Response<ApiEnvelope<UsuarioDto>> =
        Response.success(ApiEnvelope(ApiData(true, "OK", "Respuesta", UsuarioDto(id, "Prueba", 7, "ACTIVA"))))

    private fun inexistente() = respuesta(404, "USER_NOT_FOUND", success = false)

    private fun perfil(status: Int, code: String, id: String = ID1, estado: String = "ACTIVA") =
        respuesta(status, code, """{"id":"$id","nombre":"Prueba","reputacionKarma":7,"estado":"$estado"}""")

    private fun respuesta(status: Int, code: String, payload: String = "null", success: Boolean = true) =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json")
            .setBody(body(code, payload, success))

    private fun body(code: String, payload: String, success: Boolean) =
        """{"data":{"success":$success,"code":"$code","message":"Respuesta","payload":$payload}}"""

    private companion object {
        const val ID1 = "usuario-local-prueba-1"
        const val ID2 = "usuario-local-prueba-2"
    }
}
