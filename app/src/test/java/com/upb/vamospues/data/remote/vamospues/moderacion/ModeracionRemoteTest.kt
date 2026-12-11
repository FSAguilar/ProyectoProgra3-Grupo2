package com.upb.vamospues.data.remote.vamospues.moderacion

import com.google.gson.JsonParser
import com.upb.vamospues.data.auth.ProveedorIdToken
import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.upb.vamospues.model.estado.Activo
import com.upb.vamospues.model.estado.Bloqueado
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ModeracionRemoteTest {
    @get:Rule
    val server = MockWebServer()

    private val service by lazy {
        RetrofitClient.crearVamosPuesSinAuth(server.url("/v2/"))
            .create(ModeracionApiService::class.java)
    }
    private val dataSource by lazy { ModeracionRemoteDataSource(service) }
    private val comandos by lazy { RemoteModeracionComandos(dataSource) }

    @Test
    fun listarPendientesProcesa200OkYVerificaParametros() = runBlocking {
        val jsonRespuesta = """
            {
              "data": {
                "success": true,
                "code": "OK",
                "message": "Consulta exitosa",
                "payload": [
                  {
                    "id": "lobby-pend-1",
                    "organizadorId": "user-org",
                    "categoriaId": "cat-1",
                    "titulo": "Torneo de Futbol",
                    "descripcion": "Encuentro de prueba",
                    "fechaHora": "2027-08-20T16:00:00",
                    "zonaId": "America/La_Paz",
                    "cupoMaximo": 10,
                    "tipoAcceso": "AUTOMATICO",
                    "visibilidad": "PUBLICO",
                    "nivel": "PRINCIPIANTE",
                    "estado": "PENDIENTE_MODERACION",
                    "latitud": -16.5,
                    "longitud": -68.15,
                    "nombreLugar": "Cancha 1",
                    "direccion": "Av. Principal",
                    "referencia": "Puerta 2",
                    "categoria": "Futbol",
                    "organizador": "Juan Perez",
                    "requiereVerificacionEdad": 0
                  }
                ]
              }
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(jsonRespuesta))

        val result = comandos.listarPendientes("revisor-1")
        assertTrue(result is ApiCallResult.Success)
        val success = result as ApiCallResult.Success
        val lista = requireNotNull(success.data.payload)
        assertEquals(1, lista.size)

        val detalle = lista.first()
        assertEquals("lobby-pend-1", detalle.resumen.id)
        assertEquals("Torneo de Futbol", detalle.resumen.titulo)
        assertEquals("Futbol", detalle.resumen.categoria)
        assertEquals("Juan Perez", detalle.resumen.organizador)
        assertEquals("Av. Principal", detalle.direccion)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/v2/functions/vp2-get-lobbies-pendientes", request.path)

        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json")
            .setBody(jsonRespuesta.replace("lobby-pend-1", " ")))
        comprobarInvalido(200, comandos.listarPendientes("revisor-1"))
    }

    @Test
    fun enviaElIdDeLaPublicacionYLaDecisionConLaIdentidadFirebaseOriginal() = runBlocking {
        val identidad = UsuarioAutenticado("uid-firebase-revisor", "revisor@example.test")
        val proveedor = ProveedorIdToken {
            assertSame(identidad, it)
            Resultado.Exito("token-ficticio")
        }
        val comando = RemoteModeracionComandos(ModeracionRemoteDataSource(service, proveedor))
        for ((aprobar, estado) in listOf(true to "ACTIVO", false to "BLOQUEADO")) {
            server.enqueue(exito(200, "UPDATED", """{"id":"lobby-pend-1","titulo":"Encuentro","estado":"$estado"}"""))
            val resultado = comando.revisarLobbyAutenticado("lobby-pend-1", identidad.uid, aprobar, identidad)
            assertTrue(resultado is ApiCallResult.Success)

            val peticion = server.takeRequest()
            assertEquals("POST", peticion.method)
            assertEquals("/v2/functions/vp2-revisar-lobby", peticion.path)
            assertNull(peticion.getHeader("Authorization"))
            val json = JsonParser.parseString(peticion.body.readUtf8()).asJsonObject
            assertEquals(setOf("firebaseToken", "datos"), json.keySet())
            assertEquals("token-ficticio", json.get("firebaseToken").asString)
            val datos = json.getAsJsonObject("datos")
            assertEquals(setOf("id", "aprobar"), datos.keySet())
            assertEquals("lobby-pend-1", datos.get("id").asString)
            assertEquals(aprobar, datos.get("aprobar").asBoolean)
        }

        val sinIdentificador = comando.revisarLobbyAutenticado(" ", identidad.uid, aprobar = true, identidad = identidad)
        assertTrue(sinIdentificador is ApiCallResult.Failure)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun revisarLobbyApruebaYRechazaCorrectamente() = runBlocking {
        // Aprobar = true -> EstadoLobby ACTIVO
        val jsonAprueba = """
            {
              "data": {
                "success": true,
                "code": "UPDATED",
                "message": "Registro actualizado",
                "payload": {
                  "id": "lobby-pend-1",
                  "titulo": "Torneo de Futbol",
                  "estado": "ACTIVO"
                }
              }
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(jsonAprueba))

        val rAprueba = comandos.revisarLobby("lobby-pend-1", "revisor-1", aprobar = true)
        assertTrue(rAprueba is ApiCallResult.Success)
        val estadoAprueba = (rAprueba as ApiCallResult.Success).data.payload
        assertTrue(estadoAprueba is Activo)

        val req1 = server.takeRequest()
        assertEquals("POST", req1.method)
        assertEquals("/v2/functions/vp2-revisar-lobby", req1.path)

        // Aprobar = false -> EstadoLobby BLOQUEADO
        val jsonRechaza = """
            {
              "data": {
                "success": true,
                "code": "UPDATED",
                "message": "Registro actualizado",
                "payload": {
                  "id": "lobby-pend-1",
                  "titulo": "Torneo de Futbol",
                  "estado": "BLOQUEADO"
                }
              }
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(jsonRechaza))

        val rRechaza = comandos.revisarLobby("lobby-pend-1", "revisor-1", aprobar = false)
        assertTrue(rRechaza is ApiCallResult.Success)
        val estadoRechaza = (rRechaza as ApiCallResult.Success).data.payload
        assertTrue(estadoRechaza is Bloqueado)

        val req2 = server.takeRequest()
        assertEquals("POST", req2.method)
        assertEquals("/v2/functions/vp2-revisar-lobby", req2.path)
    }

    @Test
    fun moderacionManejaErrores400_403_404_409() = runBlocking {
        // 400 MISSING_PARAMS
        server.enqueue(errorBody(400, "MISSING_PARAMS", "Falta usuarioId"))
        val r400 = comandos.listarPendientes("") as ApiCallResult.Failure
        assertEquals(400, r400.httpStatus)
        assertEquals("MISSING_PARAMS", r400.data?.code)

        // 403 FORBIDDEN
        server.enqueue(errorBody(403, "FORBIDDEN", "No es revisor autorizado"))
        val r403 = comandos.revisarLobby("l-1", "user-sin-permisos", true) as ApiCallResult.Failure
        assertEquals(403, r403.httpStatus)

        // 404 LOBBY_NOT_FOUND
        server.enqueue(errorBody(404, "LOBBY_NOT_FOUND", "Lobby no existe"))
        val r404 = comandos.revisarLobby("l-inexistente", "revisor-1", true) as ApiCallResult.Failure
        assertEquals(404, r404.httpStatus)

        // 409 INVALID_STATE
        server.enqueue(errorBody(409, "INVALID_STATE", "El lobby no esta pendiente de moderacion"))
        val r409 = comandos.revisarLobby("l-activo", "revisor-1", true) as ApiCallResult.Failure
        assertEquals(409, r409.httpStatus)
        assertEquals("INVALID_STATE", r409.data?.code)
    }

    @Test
    fun pendientesDistingueListaVaciaDeRespuestaInvalida() = runBlocking {
        for ((http, codigo, payload) in listOf(
            Triple(201, "OK", "[]"),
            Triple(200, "UPDATED", "[]"),
            Triple(200, "OK", "null"),
            Triple(200, "OK", "[null]"),
            Triple(200, "OK", """[{"id":"lobby-1","titulo":"Sin fecha","descripcion":"Parcial","cupoMaximo":2}]"""),
        )) {
            server.enqueue(exito(http, codigo, payload))
            comprobarInvalido(http, comandos.listarPendientes("revisor-1"))
        }
        server.enqueue(exito(200, "OK", "[]"))
        val resultado = comandos.listarPendientes("revisor-1") as ApiCallResult.Success
        assertEquals(emptyList<Any>(), resultado.data.payload)
    }

    @Test
    fun revisarRechazaHttpCodigoPayloadYEstadoIncompatibles() = runBlocking {
        val valido = """{"id":"lobby-1","titulo":"Encuentro","estado":"ACTIVO"}"""
        for ((http, codigo, payload) in listOf(
            Triple(201, "UPDATED", valido),
            Triple(200, "OK", valido),
            Triple(200, "UPDATED", "null"),
            Triple(200, "UPDATED", """{"id":"lobby-1","titulo":"Encuentro"}"""),
            Triple(200, "UPDATED", valido.replace("ACTIVO", "ACTIVA")),
        )) {
            server.enqueue(exito(http, codigo, payload))
            comprobarInvalido(http, comandos.revisarLobby("lobby-1", "revisor-1", aprobar = true))
        }
    }

    private fun comprobarInvalido(http: Int, resultado: ApiCallResult<*>) {
        assertTrue(resultado is ApiCallResult.Failure)
        resultado as ApiCallResult.Failure
        assertEquals(ApiFailureKind.INVALID_JSON, resultado.kind)
        assertEquals(http, resultado.httpStatus)
    }

    private fun exito(http: Int, codigo: String, payload: String) =
        MockResponse().setResponseCode(http).setHeader("Content-Type", "application/json")
            .setBody("""{"data":{"success":true,"code":"$codigo","message":"Respuesta","payload":$payload}}""")

    private fun errorBody(status: Int, code: String, message: String): MockResponse =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(
            """{"data":{"success":false,"code":"$code","message":"$message","payload":null}}"""
        )
}
