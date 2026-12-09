package com.example.vamospues.data.remote.vamospues.lobbies.write

import com.example.vamospues.data.lobbies.SolicitudCrearLobby
import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime

class LobbiesWriteRemoteTest {
    @get:Rule
    val server = MockWebServer()

    private val service by lazy {
        RetrofitClient.crearVamosPues(server.url("/v2/")) { "token-ficticio" }
            .create(LobbiesWriteApiService::class.java)
    }
    private val dataSource by lazy { LobbiesWriteRemoteDataSource(service) }
    private val comandos by lazy { RemoteLobbyComandos(dataSource) }

    private val solicitudPrueba = SolicitudCrearLobby(
        titulo = "Ajedrez nocturno",
        descripcion = "Partida casual",
        fechaHora = LocalDateTime.of(2027, 6, 15, 18, 0, 0),
        cupoMaximo = 4,
        tipoAcceso = TipoAcceso.AUTOMATICO,
        visibilidad = Visibilidad.PUBLICO,
        categoriaId = "cat-ajedrez",
        ubicacion = Ubicacion(
            latitud = -16.5000,
            longitud = -68.1500,
            nombreLugar = "Plaza San Francisco",
            direccion = "Av. Mariscal Santa Cruz",
            referencia = "Cerca al atrio",
        ),
        nivel = NivelHabilidad.PRINCIPIANTE,
    )

    @Test
    fun crearLobbyProcesa201CreatedYVerificaPeticion() = runBlocking {
        val jsonRespuesta = """
            {
              "data": {
                "success": true,
                "code": "CREATED",
                "message": "Lobby creado exitosamente",
                "payload": {
                  "id": "lobby-remoto-123",
                  "titulo": "Ajedrez nocturno",
                  "tipoAcceso": "AUTOMATICO",
                  "visibilidad": "PUBLICO",
                  "nivel": "PRINCIPIANTE",
                  "estado": "PENDIENTE_MODERACION"
                }
              }
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(201).setHeader("Content-Type", "application/json").setBody(jsonRespuesta))

        val result = comandos.crearLobby("org-1", solicitudPrueba)
        assertTrue(result is ApiCallResult.Success)
        val success = result as ApiCallResult.Success
        assertEquals(201, success.httpStatus)
        assertEquals("lobby-remoto-123", success.data.payload)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/v2/functions/crear-lobby", request.path)
        val bodyStr = request.body.readUtf8()
        val expectedBody = """
            {
              "organizadorId": "org-1",
              "categoriaId": "cat-ajedrez",
              "titulo": "Ajedrez nocturno",
              "descripcion": "Partida casual",
              "fechaHora": "2027-06-15T18:00:00",
              "zonaId": "America/La_Paz",
              "cupoMaximo": 4,
              "tipoAcceso": "AUTOMATICO",
              "visibilidad": "PUBLICO",
              "nivel": "PRINCIPIANTE",
              "latitud": -16.5,
              "longitud": -68.15,
              "nombreLugar": "Plaza San Francisco",
              "direccion": "Av. Mariscal Santa Cruz",
              "referencia": "Cerca al atrio"
            }
        """.trimIndent()
        assertEquals(JsonParser.parseString(expectedBody), JsonParser.parseString(bodyStr))
    }

    @Test
    fun crearLobbyManejaErrores400_403_404_422() = runBlocking {
        // 400 INVALID_DATA
        server.enqueue(errorBody(400, "INVALID_DATA", "Datos invalidos"))
        val r400 = comandos.crearLobby("org-1", solicitudPrueba) as ApiCallResult.Failure
        assertEquals(400, r400.httpStatus)
        assertEquals("INVALID_DATA", r400.data?.code)

        // 403 USER_INACTIVE
        server.enqueue(errorBody(403, "USER_INACTIVE", "Cuenta inactiva"))
        val r403 = comandos.crearLobby("org-1", solicitudPrueba) as ApiCallResult.Failure
        assertEquals(403, r403.httpStatus)
        assertEquals("USER_INACTIVE", r403.data?.code)

        // 404 CATEGORY_NOT_FOUND
        server.enqueue(errorBody(404, "CATEGORY_NOT_FOUND", "Categoria no existe"))
        val r404 = comandos.crearLobby("org-1", solicitudPrueba) as ApiCallResult.Failure
        assertEquals(404, r404.httpStatus)
        assertEquals("CATEGORY_NOT_FOUND", r404.data?.code)

        // 422 INVALID_DATE
        server.enqueue(errorBody(422, "INVALID_DATE", "Fecha pasada"))
        val r422 = comandos.crearLobby("org-1", solicitudPrueba) as ApiCallResult.Failure
        assertEquals(422, r422.httpStatus)
        assertEquals("INVALID_DATE", r422.data?.code)
    }

    @Test
    fun actualizarLobbyProcesa200UpdatedYErrores() = runBlocking {
        val jsonExito = """
            {
              "data": {
                "success": true,
                "code": "UPDATED",
                "message": "Lobby actualizado",
                "payload": {
                  "id": "lobby-1",
                  "titulo": "Ajedrez nocturno",
                  "cupoMaximo": 4
                }
              }
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(jsonExito))

        val result = comandos.actualizarLobby("lobby-1", "org-1", solicitudPrueba)
        assertTrue(result is ApiCallResult.Success)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/v2/functions/actualizar-lobby?id=lobby-1&usuarioId=org-1", request.path)

        // 403 FORBIDDEN
        server.enqueue(errorBody(403, "FORBIDDEN", "Solo el organizador puede editar"))
        val r403 = comandos.actualizarLobby("lobby-1", "user-2", solicitudPrueba) as ApiCallResult.Failure
        assertEquals(403, r403.httpStatus)
        assertEquals("FORBIDDEN", r403.data?.code)
    }

    @Test
    fun eliminarLobbyProcesa200DeletedY409HasDependenciesSinCascada() = runBlocking {
        val jsonExito = """
            {
              "data": {
                "success": true,
                "code": "DELETED",
                "message": "Lobby eliminado",
                "payload": {
                  "id": "lobby-1",
                  "titulo": "Ajedrez"
                }
              }
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(jsonExito))

        val result = comandos.eliminarLobby("lobby-1", "org-1")
        assertTrue(result is ApiCallResult.Success)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/v2/functions/eliminar-lobby?id=lobby-1&usuarioId=org-1", request.path)
        assertEquals("{}", request.body.readUtf8().trim())

        // 409 HAS_DEPENDENCIES sin simular cascada ni borrado local
        server.enqueue(errorBody(409, "HAS_DEPENDENCIES", "El lobby tiene participaciones confirmadas"))
        val r409 = comandos.eliminarLobby("lobby-1", "org-1") as ApiCallResult.Failure
        assertEquals(ApiFailureKind.BUSINESS, r409.kind)
        assertEquals(409, r409.httpStatus)
        assertEquals("HAS_DEPENDENCIES", r409.data?.code)
    }

    private fun errorBody(status: Int, code: String, message: String): MockResponse =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(
            """{"data":{"success":false,"code":"$code","message":"$message","payload":null}}"""
        )
}
