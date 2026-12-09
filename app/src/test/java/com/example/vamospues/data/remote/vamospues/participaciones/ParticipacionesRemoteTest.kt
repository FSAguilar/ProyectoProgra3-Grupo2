package com.example.vamospues.data.remote.vamospues.participaciones

import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.example.vamospues.model.enums.EstadoParticipacion
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.Instant

class ParticipacionesRemoteTest {
    @get:Rule
    val server = MockWebServer()

    private val comandos by lazy {
        ParticipacionComandosRemotos(
            ParticipacionesRemoteDataSource(
                RetrofitClient.crearVamosPues(server.url("/v2/")) { "token-ficticio" }
                    .create(ParticipacionesApiService::class.java),
            ),
        )
    }

    @Test
    fun listaMapeaNombreFechaEstadoYCheckIn() = runBlocking {
        server.enqueue(respuesta(200, "OK", """
            [{"lobbyId":"lobby-1","usuarioId":"user-1","fechaUnion":"2026-12-09T01:04:42.518Z","estado":"CONFIRMADA","checkInRealizado":1,"nombre":"Ana"}]
        """))

        val resultado = comandos.listarParticipaciones("lobby-1", "user-1")
        val participante = (resultado as ApiCallResult.Success).data.payload!!.single()

        assertEquals("/v2/functions/get-participaciones?lobbyId=lobby-1&usuarioId=user-1", server.takeRequest().path)
        assertEquals("Ana", participante.nombre)
        assertEquals(Instant.parse("2026-12-09T01:04:42.518Z"), participante.fechaUnion)
        assertEquals(EstadoParticipacion.CONFIRMADA, participante.estado)
        assertTrue(participante.checkInRealizado)
    }

    @Test
    fun cicloDeEscriturasRespetaRutasQueriesYBodies() = runBlocking {
        server.enqueue(respuesta(201, "CREATED", participacionJson("PENDIENTE")))
        val creada = comandos.participar("lobby-1", "user-1") as ApiCallResult.Success
        assertEquals(EstadoParticipacion.PENDIENTE, creada.data.payload!!.estado)
        comprobarPost(
            "/v2/functions/crear-participacion",
            """{"lobbyId":"lobby-1","usuarioId":"user-1"}""",
        )

        server.enqueue(respuesta(200, "UPDATED", participacionJson("CANCELADA")))
        comandos.cancelarParticipacion("lobby-1", "user-1")
        comprobarPost("/v2/functions/actualizar-participacion?lobbyId=lobby-1&usuarioId=user-1", null)

        server.enqueue(respuesta(200, "UPDATED", participacionJson("CONFIRMADA")))
        comandos.resolverSolicitud("lobby-1", "organizador-1", "user-1", aprobar = true)
        comprobarPost(
            "/v2/functions/resolver-solicitud?lobbyId=lobby-1&usuarioId=organizador-1&participanteId=user-1",
            """{"aprobar":true}""",
        )

        server.enqueue(respuesta(200, "DELETED", participacionJson("CANCELADA")))
        comandos.eliminarParticipacion("lobby-1", "user-1")
        comprobarPost("/v2/functions/eliminar-participacion?lobbyId=lobby-1&usuarioId=user-1", null)
    }

    @Test
    fun conservaErroresDeNegocioYNoLosConvierteEnExito() = runBlocking {
        server.enqueue(respuesta(409, "LOBBY_FULL", "null", success = false))

        val fallo = comandos.participar("lobby-1", "user-1") as ApiCallResult.Failure

        assertEquals(ApiFailureKind.BUSINESS, fallo.kind)
        assertEquals(409, fallo.httpStatus)
        assertEquals("LOBBY_FULL", fallo.data?.code)
    }

    @Test
    fun payloadInvalidoDeParticipacionEsErrorDeContrato() = runBlocking {
        server.enqueue(respuesta(200, "UPDATED", participacionJson("CONFIRMADA", checkIn = 2)))

        val fallo = comandos.cancelarParticipacion("lobby-1", "user-1") as ApiCallResult.Failure

        assertEquals(ApiFailureKind.INVALID_JSON, fallo.kind)
        assertEquals(200, fallo.httpStatus)
    }

    @Test
    fun mapperRechazaFechaNoIso() = runBlocking {
        server.enqueue(respuesta(200, "OK", """
            [{"lobbyId":"lobby-1","usuarioId":"user-1","fechaUnion":"fecha-local","estado":"PENDIENTE","checkInRealizado":0,"nombre":"Ana"}]
        """))

        val fallo = comandos.listarParticipaciones("lobby-1", "user-1") as ApiCallResult.Failure

        assertEquals(ApiFailureKind.INVALID_JSON, fallo.kind)
    }

    private fun comprobarPost(path: String, body: String?) {
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals(path, request.path)
        if (body == null) {
            assertEquals(0L, request.bodySize)
        } else {
            assertEquals(JsonParser.parseString(body), JsonParser.parseString(request.body.readUtf8()))
        }
    }

    private fun participacionJson(estado: String, checkIn: Int = 0) =
        """{"lobbyId":"lobby-1","usuarioId":"user-1","fechaUnion":"2026-12-09T01:04:42.518Z","estado":"$estado","checkInRealizado":$checkIn}"""

    private fun respuesta(status: Int, code: String, payload: String, success: Boolean = true) =
        MockResponse().setResponseCode(status)
            .setHeader("Content-Type", "application/json")
            .setBody("""{"data":{"success":$success,"code":"$code","message":"Respuesta","payload":$payload}}""")
}
