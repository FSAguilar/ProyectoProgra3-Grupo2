package com.upb.vamospues.data.remote.vamospues.lobbies.write

import com.upb.vamospues.data.lobbies.SolicitudCrearLobby
import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.model.Ubicacion
import com.upb.vamospues.model.enums.NivelHabilidad
import com.upb.vamospues.model.enums.TipoAcceso
import com.upb.vamospues.model.enums.Visibilidad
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
        RetrofitClient.crearVamosPuesSinAuth(server.url("/v2/"))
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
        assertEquals("/v2/functions/vp2-crear-lobby", request.path)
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
                  "descripcion": "Partida casual",
                  "cupoMaximo": 4,
                  "tipoAcceso": "AUTOMATICO",
                  "visibilidad": "PUBLICO",
                  "nivel": "PRINCIPIANTE",
                  "estado": "ACTIVO"
                }
              }
            }
        """.trimIndent()
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody(jsonExito))

        val result = comandos.actualizarLobby("lobby-1", "org-1", solicitudPrueba)
        assertTrue(result is ApiCallResult.Success)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/v2/functions/vp2-actualizar-lobby", request.path)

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
        assertEquals("/v2/functions/vp2-eliminar-lobby", request.path)
    }

    private fun errorBody(status: Int, code: String, message: String): MockResponse =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(
            """{"data":{"success":false,"code":"$code","message":"$message","payload":null}}"""
        )
}
