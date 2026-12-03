package com.example.vamospues.data.remote.qr

import com.example.vamospues.util.Resultado
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QrRemoteDataSourceTest {
    private lateinit var mockWebServer: MockWebServer
    private lateinit var dataSource: QrRemoteDataSource

    @Before
    fun setUp() {
        mockWebServer = MockWebServer()
        mockWebServer.start()
        val api = QrApiService.crear(mockWebServer.url("/").toString())
        dataSource = QrRemoteDataSource.crear(
            api = api,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    @Test
    fun `descargarQrPng devuelve PNG valido y envia parametros esperados`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "image/png")
                .setBody(Buffer().write(PNG_VALIDO_1X1)),
        )

        val resultado = dataSource.descargarQrPng("vamospues-demo-lobby-1")

        assertTrue(resultado is Resultado.Exito)
        assertArrayEquals(PNG_VALIDO_1X1, (resultado as Resultado.Exito).datos)

        val request = mockWebServer.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/create-qr-code/", request.requestUrl?.encodedPath)
        assertEquals("250x250", request.requestUrl?.queryParameter("size"))
        assertEquals("png", request.requestUrl?.queryParameter("format"))
        assertEquals("vamospues-demo-lobby-1", request.requestUrl?.queryParameter("data"))
    }

    @Test
    fun `descargarQrPng maneja error HTTP 404 y 500`() = runTest {
        mockWebServer.enqueue(MockResponse().setResponseCode(404).setBody("Not Found"))
        val error404 = dataSource.descargarQrPng("demo-lobby-1")
        assertTrue(error404 is Resultado.Error)
        assertTrue((error404 as Resultado.Error).mensaje.contains("404"))

        mockWebServer.enqueue(MockResponse().setResponseCode(500).setBody("Server Error"))
        val error500 = dataSource.descargarQrPng("demo-lobby-1")
        assertTrue(error500 is Resultado.Error)
        assertTrue((error500 as Resultado.Error).mensaje.contains("500"))
    }

    @Test
    fun `descargarQrPng rechaza respuesta vacia`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "image/png")
                .setBody(Buffer()),
        )

        val resultado = dataSource.descargarQrPng("demo-lobby-1")

        assertTrue(resultado is Resultado.Error)
    }

    @Test
    fun `descargarQrPng rechaza respuesta invalida no PNG o truncada`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "text/html")
                .setBody("<html>error</html>"),
        )
        assertTrue(dataSource.descargarQrPng("demo-lobby-1") is Resultado.Error)

        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "image/png")
                .setBody(Buffer().write("no-es-un-png".toByteArray(StandardCharsets.UTF_8))),
        )
        assertTrue(dataSource.descargarQrPng("demo-lobby-1") is Resultado.Error)

        val pngTruncado = PNG_VALIDO_1X1.copyOfRange(0, 12)
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "image/png")
                .setBody(Buffer().write(pngTruncado)),
        )
        assertTrue(dataSource.descargarQrPng("demo-lobby-1") is Resultado.Error)
    }

    @Test
    fun `descargarQrPng maneja fallo de red`() = runTest {
        mockWebServer.enqueue(
            MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START),
        )

        val resultado = dataSource.descargarQrPng("demo-lobby-1")

        assertTrue(resultado is Resultado.Error)
    }

    @Test
    fun `descargarQrPng rechaza datos vacios, coordenadas y credenciales sin llamar red`() = runTest {
        val entradasInvalidas = listOf(
            "",
            "   ",
            "-16.4956,-68.1336",
            "token=abc123",
            "password-secreta",
            "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjMifQ",
        )

        for (entrada in entradasInvalidas) {
            val resultado = dataSource.descargarQrPng(entrada)
            assertTrue("Se esperaba error para: $entrada", resultado is Resultado.Error)
        }
        assertEquals(0, mockWebServer.requestCount)
    }

    @Test(expected = CancellationException::class)
    fun `descargarQrPng relanza CancellationException`() = runTest {
        val apiCancelada = object : QrApiService {
            override suspend fun generarQrPng(
                data: String,
                size: String,
                format: String,
            ): ResponseBody {
                throw CancellationException("cancelado")
            }
        }
        val fuente = QrRemoteDataSource(api = apiCancelada, ioDispatcher = UnconfinedTestDispatcher())

        fuente.descargarQrPng("demo-lobby-1")
    }

    companion object {
        val PNG_VALIDO_1X1 = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52,
            0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x01,
            0x08, 0x06, 0x00, 0x00, 0x00, 0x1F, 0x15, 0xC4.toByte(), 0x89.toByte(),
            0x00, 0x00, 0x00, 0x0A, 0x49, 0x44, 0x41, 0x54,
            0x78, 0x9C.toByte(), 0x63, 0x00, 0x01, 0x00, 0x00, 0x05, 0x00, 0x01,
            0x0D, 0x0A, 0x2D, 0xB4.toByte(),
            0x00, 0x00, 0x00, 0x00, 0x49, 0x45, 0x4E, 0x44,
            0xAE.toByte(), 0x42, 0x60, 0x82.toByte(),
        )
    }
}
