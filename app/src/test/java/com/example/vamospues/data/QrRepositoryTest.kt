package com.example.vamospues.data

import com.example.vamospues.data.remote.qr.QrApiService
import com.example.vamospues.data.remote.qr.QrRemoteDataSource
import com.example.vamospues.data.remote.qr.QrRemoteDataSourceTest.Companion.PNG_VALIDO_1X1
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.SocketPolicy
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class QrRepositoryTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var mockWebServer: MockWebServer
    private lateinit var repository: QrRepository
    private val dispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        mockWebServer = MockWebServer()
        mockWebServer.start()
        val api = QrApiService.crear(mockWebServer.url("/").toString())
        val dataSource = QrRemoteDataSource(api = api, ioDispatcher = dispatcher)
        repository = QrRepository(
            remoteDataSource = dataSource,
            cacheDir = tempFolder.root,
            ioDispatcher = dispatcher,
            defaultDispatcher = dispatcher,
            bitmapDecoder = { null },
        )
    }

    @After
    fun tearDown() {
        mockWebServer.shutdown()
    }

    @Test
    fun `obtenerQrPng guarda y reutiliza cache de archivos`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "image/png")
                .setBody(Buffer().write(PNG_VALIDO_1X1)),
        )

        val primero = repository.obtenerQrPng("demo-lobby-1")
        val segundo = repository.obtenerQrPng("demo-lobby-1")

        assertTrue(primero is Resultado.Exito)
        assertTrue(segundo is Resultado.Exito)
        assertArrayEquals(PNG_VALIDO_1X1, (primero as Resultado.Exito).datos)
        assertArrayEquals(PNG_VALIDO_1X1, (segundo as Resultado.Exito).datos)
        assertEquals(1, mockWebServer.requestCount)
    }

    @Test
    fun `obtenerQrPng con forzarRecarga consulta la red nuevamente`() = runTest {
        repeat(2) {
            mockWebServer.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "image/png")
                    .setBody(Buffer().write(PNG_VALIDO_1X1)),
            )
        }

        assertTrue(repository.obtenerQrPng("demo-lobby-1") is Resultado.Exito)
        assertTrue(repository.obtenerQrPng("demo-lobby-1", forzarRecarga = true) is Resultado.Exito)
        assertEquals(2, mockWebServer.requestCount)
    }

    @Test
    fun `obtenerQrArchivo devuelve archivo PNG valido en disco`() = runTest {
        mockWebServer.enqueue(
            MockResponse()
                .setResponseCode(200)
                .addHeader("Content-Type", "image/png")
                .setBody(Buffer().write(PNG_VALIDO_1X1)),
        )

        val resultado = repository.obtenerQrArchivo("demo-lobby-archivo")

        assertTrue(resultado is Resultado.Exito)
        val archivo = (resultado as Resultado.Exito).datos
        assertTrue(archivo.exists())
        assertArrayEquals(PNG_VALIDO_1X1, archivo.readBytes())
    }

    @Test
    fun `obtenerQrPng descarta archivo cache corrupto y reintenta red`() = runTest {
        repeat(2) {
            mockWebServer.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "image/png")
                    .setBody(Buffer().write(PNG_VALIDO_1X1)),
            )
        }

        assertTrue(repository.obtenerQrPng("demo-lobby-2") is Resultado.Exito)
        val archivoCache = tempFolder.root.listFiles()!!.single { it.name.endsWith(".png") }
        archivoCache.writeText("no-es-png")

        val resultado = repository.obtenerQrPng("demo-lobby-2")

        assertTrue(resultado is Resultado.Exito)
        assertArrayEquals(PNG_VALIDO_1X1, (resultado as Resultado.Exito).datos)
        assertEquals(2, mockWebServer.requestCount)
    }

    @Test
    fun `obtenerQrPng propaga error HTTP y error de red cuando no hay cache`() = runTest {
        mockWebServer.enqueue(MockResponse().setResponseCode(503))
        assertTrue(repository.obtenerQrPng("demo-http-error") is Resultado.Error)

        mockWebServer.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START))
        assertTrue(repository.obtenerQrPng("demo-red-error") is Resultado.Error)
    }

    @Test
    fun `decodificarQrBitmap devuelve error cuando los bytes no son PNG o falla decodificacion`() = runTest {
        val invalido = repository.decodificarQrBitmap(byteArrayOf(1, 2, 3))
        assertTrue(invalido is Resultado.Error)

        val falloDecoder = repository.decodificarQrBitmap(PNG_VALIDO_1X1)
        assertTrue(falloDecoder is Resultado.Error)
    }

    @Test
    fun `limpiarCache borra archivos cacheados`() = runTest {
        repeat(2) {
            mockWebServer.enqueue(
                MockResponse()
                    .setResponseCode(200)
                    .addHeader("Content-Type", "image/png")
                    .setBody(Buffer().write(PNG_VALIDO_1X1)),
            )
        }

        assertTrue(repository.obtenerQrPng("demo-limpiar") is Resultado.Exito)
        assertTrue(repository.limpiarCache() is Resultado.Exito)
        assertTrue(repository.obtenerQrPng("demo-limpiar") is Resultado.Exito)
        assertEquals(2, mockWebServer.requestCount)
    }
}
