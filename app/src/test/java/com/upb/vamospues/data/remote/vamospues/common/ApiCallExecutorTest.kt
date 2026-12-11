package com.upb.vamospues.data.remote.vamospues.common

import com.upb.vamospues.data.auth.NotificadorAccesoRestringido
import com.upb.vamospues.data.remote.RetrofitClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Url

class ApiCallExecutorTest {
    @get:Rule
    val server = MockWebServer()

    private interface ServicioVp2 {
        @POST("functions/vp2-get-lobby")
        suspend fun detalle(@Body cuerpo: SolicitudAutenticada<Map<String, String>>): Response<ApiEnvelope<Payload>>

        @GET("functions/get-lobby")
        suspend fun legacy(): Response<ApiEnvelope<Payload>>
    }

    @Test
    fun clienteRealBloqueaLegacyYNotificaUn403SinEnviarBearer() = runBlocking {
        var notificaciones = 0
        val autenticado = RetrofitClient.crearVamosPuesAutenticado(
            NotificadorAccesoRestringido { notificaciones++ },
            server.url("/v2/"),
        ).create(ServicioVp2::class.java)

        assertTrue(ApiCallExecutor.execute { autenticado.legacy() } is ApiCallResult.Failure)
        assertEquals(0, server.requestCount)
        server.enqueue(json(403, """{"data":{"success":false,"code":"FORBIDDEN","message":"Denegado","payload":null}}"""))
        val cuerpo = SolicitudAutenticada("token-ficticio", mapOf("id" to "lobby"))
        val denegado = ApiCallExecutor.execute { autenticado.detalle(cuerpo) } as ApiCallResult.Failure
        assertEquals(403, denegado.httpStatus)
        assertEquals(1, notificaciones)
        val solicitud = server.takeRequest()
        assertEquals("/v2/functions/vp2-get-lobby", solicitud.path)
        assertNull(solicitud.getHeader("Authorization"))
        assertTrue(solicitud.body.readUtf8().contains("\"firebaseToken\":\"token-ficticio\""))
    }

    private val service by lazy { service { "token-ficticio" } }

    @Test
    fun getYPostRespetanRutaBearerYEstadoHttp() = runBlocking {
        for (status in listOf(200, 201)) {
            server.enqueue(json(status, """{"data":{"success":true,"code":"OK","message":"Correcto","payload":{"id":"x"}},"metadata":{"elapsedMs":2.5,"otro":10}}"""))
            val result = ApiCallExecutor.execute { if (status == 200) service.get() else service.post() }
                as ApiCallResult.Success
            assertEquals(status, result.httpStatus)
            assertEquals("OK", result.data.code)
            assertEquals("Correcto", result.data.message)
            assertEquals(Payload("x"), result.data.payload)
            assertEquals(2.5, result.metadata?.elapsedMs ?: 0.0, 0.0)
            val request = server.takeRequest()
            assertEquals("Bearer token-ficticio", request.getHeader("Authorization"))
            assertEquals(if (status == 200) "GET" else "POST", request.method)
            assertEquals(
                if (status == 200) "/v2/functions/get-usuarios" else "/v2/functions/crear-usuario",
                request.path,
            )
        }
    }

    @Test
    fun conservaLosCodigosDeNegocioYElPayloadDeError() = runBlocking {
        val codes = mapOf(
            400 to "MISSING_PARAMS",
            403 to "FORBIDDEN",
            404 to "USER_NOT_FOUND",
            409 to "HAS_DEPENDENCIES",
            422 to "VALIDATION_ERROR",
        )
        for ((status, code) in codes) {
            server.enqueue(json(status, """{"data":{"success":false,"code":"$code","message":"Detalle","payload":{"otro":7}}}"""))
            val result = ApiCallExecutor.execute { service.get() } as ApiCallResult.Failure
            assertEquals(ApiFailureKind.BUSINESS, result.kind)
            assertEquals(status, result.httpStatus)
            assertEquals(code, result.data?.code)
            assertEquals("Detalle", result.data?.message)
            assertEquals(7, result.data?.payload?.asJsonObject?.get("otro")?.asInt)
        }
    }

    @Test
    fun preservaPayloadDeNegocioEnUnDosCientosSinConvertirloAlDtoDeExito() = runBlocking {
        server.enqueue(json(200, """{"data":{"success":false,"code":"INVALID_STATE","message":"Detalle","payload":[7]}}"""))
        val result = ApiCallExecutor.execute { service.get() } as ApiCallResult.Failure
        assertEquals(ApiFailureKind.BUSINESS, result.kind)
        assertEquals(200, result.httpStatus)
        assertEquals(7, result.data?.payload?.asJsonArray?.get(0)?.asInt)
    }

    @Test
    fun distingueGatewaySinEnvelopeDeJsonInvalido() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500).setBody("<html>Gateway</html>"))
        server.enqueue(json(403, """{"error":"Forbidden"}"""))
        server.enqueue(json(500, """{"data":"""))
        server.enqueue(json(200, """{"data":"""))
        server.enqueue(json(200, """{"data":{"success":"true","code":"OK","message":"Incorrecto","payload":null}}"""))

        for ((status, kind) in listOf(
            500 to ApiFailureKind.GATEWAY,
            403 to ApiFailureKind.GATEWAY,
            500 to ApiFailureKind.INVALID_JSON,
            200 to ApiFailureKind.INVALID_JSON,
            200 to ApiFailureKind.INVALID_JSON,
        )) {
            val result = ApiCallExecutor.execute { service.get() } as ApiCallResult.Failure
            assertEquals(status, result.httpStatus)
            assertEquals(kind, result.kind)
            assertNull(result.data)
        }
    }

    @Test
    fun bloqueaSaltoDeOrigenYNoSigueRedirecciones() = runBlocking {
        MockWebServer().use { otro ->
            otro.start()
            val destino = otro.url("/v2/functions/get-usuarios").toString()
            val directo = ApiCallExecutor.execute { service.getUrl(destino) } as ApiCallResult.Failure
            assertEquals(ApiFailureKind.ORIGIN_REJECTED, directo.kind)
            assertEquals(0, otro.requestCount)

            server.enqueue(MockResponse().setResponseCode(302).setHeader("Location", destino))
            val redirect = ApiCallExecutor.execute { service.get() } as ApiCallResult.Failure
            assertEquals(302, redirect.httpStatus)
            assertEquals(1, server.requestCount)
            assertEquals(0, otro.requestCount)
        }
    }

    @Test
    fun noEnviaSolicitudesSinCredencialYElClienteGeneralNoAgregaBearer() = runBlocking {
        val result = ApiCallExecutor.execute { service { null }.get() } as ApiCallResult.Failure
        assertEquals(ApiFailureKind.ACCESS_UNAVAILABLE, result.kind)
        assertEquals(0, server.requestCount)

        server.enqueue(json(200, """{"data":{"success":true,"code":"OK","message":"Correcto","payload":{"id":"x"}}}"""))
        val general = RetrofitClient.crear(server.url("/v2/").toString()).create(Service::class.java)
        assertTrue(general.get().isSuccessful)
        assertNull(server.takeRequest().getHeader("Authorization"))
    }

    @Test
    fun noRepitePostAnteRetryAfterOCorteDeConexion() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(503).setHeader("Retry-After", "0"))
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
        val status = ApiCallExecutor.execute { service.post() } as ApiCallResult.Failure
        assertEquals(503, status.httpStatus)
        assertEquals(1, server.requestCount)

        val io = ApiCallExecutor.execute { service.post() } as ApiCallResult.Failure
        assertEquals(ApiFailureKind.IO, io.kind)
        assertNull(io.httpStatus)
        assertEquals(2, server.requestCount)
    }

    @Test
    fun relanzaCancelacion() = runBlocking {
        val cancellation = CancellationException("Prueba")
        try {
            ApiCallExecutor.execute<Payload> { throw cancellation }
            fail("Se esperaba CancellationException")
        } catch (actual: CancellationException) {
            assertSame(cancellation, actual)
        }
    }

    private fun service(credential: VamosPuesCredentialProvider): Service =
        RetrofitClient.crearVamosPues(server.url("/v2/"), credential).create(Service::class.java)

    private fun json(status: Int, body: String): MockResponse =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json").setBody(body)

    data class Payload(val id: String)

    interface Service {
        @GET("functions/get-usuarios")
        suspend fun get(): Response<ApiEnvelope<Payload>>

        @GET
        suspend fun getUrl(@Url url: String): Response<ApiEnvelope<Payload>>

        @POST("functions/crear-usuario")
        suspend fun post(): Response<ApiEnvelope<Payload>>
    }
}
