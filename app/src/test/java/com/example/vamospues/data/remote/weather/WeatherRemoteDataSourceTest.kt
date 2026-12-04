package com.example.vamospues.data.remote.weather

import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.model.CondicionClimatica
import com.example.vamospues.model.Pronostico
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime

class WeatherRemoteDataSourceTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer().also { it.start() }
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun mapeaRespuestaValidaOrdenadaYEnviaLosParametrosDocumentados() = runBlocking {
        server.enqueue(MockResponse().setBody(fixture("forecast_ok.json")))

        val resultado = source().obtenerPronostico(PLAZA_MURILLO_LAT, PLAZA_MURILLO_LON)

        val horas = (resultado as Resultado.Exito).datos
        assertEquals(
            listOf(17, 18, 19).map { LocalDateTime.of(2026, 12, 3, it, 0) },
            horas.map(Pronostico::fechaHora),
        )
        val primera = horas.first()
        assertEquals(12.1, primera.temperaturaCelsius!!, 0.0)
        assertEquals(10, primera.probabilidadPrecipitacion)
        assertEquals(2, primera.codigoWmo)
        assertEquals(CondicionClimatica.PARCIALMENTE_NUBLADO, primera.condicion)
        assertEquals(14.5, primera.vientoKmH!!, 0.0)
        // Se conservan las coordenadas pedidas (normalizadas), no la celda del modelo.
        assertEquals(-16.496, primera.latitud, 0.0)
        assertEquals(-68.134, primera.longitud, 0.0)
        assertEquals(CondicionClimatica.LLUVIA_LIGERA, horas.last().condicion)

        val url = server.takeRequest().requestUrl!!
        assertEquals("/v1/forecast", url.encodedPath)
        assertEquals("-16.496", url.queryParameter("latitude"))
        assertEquals("-68.134", url.queryParameter("longitude"))
        assertEquals(
            "temperature_2m,precipitation_probability,weather_code,wind_speed_10m",
            url.queryParameter("hourly"),
        )
        assertEquals("America/La_Paz", url.queryParameter("timezone"))
        assertEquals("7", url.queryParameter("forecast_days"))
        assertEquals("celsius", url.queryParameter("temperature_unit"))
        assertEquals("kmh", url.queryParameter("wind_speed_unit"))
        assertNull("Open-Meteo no usa API Key", url.queryParameter("apikey"))
    }

    @Test
    fun aceptaUbicacionDelDominio() = runBlocking {
        server.enqueue(MockResponse().setBody(fixture("forecast_ok.json")))
        val ubicacion = Ubicacion(PLAZA_MURILLO_LAT, PLAZA_MURILLO_LON, "Plaza Murillo", "La Paz", "")

        assertTrue(source().obtenerPronostico(ubicacion) is Resultado.Exito)
        assertEquals("-16.496", server.takeRequest().requestUrl!!.queryParameter("latitude"))
    }

    @Test
    fun respuestaVaciaEsUnExitoSinHoras() = runBlocking {
        server.enqueue(MockResponse().setBody(fixture("forecast_empty.json")))
        assertEquals(Resultado.Exito(emptyList<Pronostico>()), source().obtenerPronostico(-16.5, -68.1))
    }

    @Test
    fun valoresAusentesFueraDeRangoOCodigosDesconocidosQuedanNulos() = runBlocking {
        server.enqueue(MockResponse().setBody(fixture("forecast_nulls.json")))

        val horas = (source().obtenerPronostico(-16.5, -68.1) as Resultado.Exito).datos

        assertEquals(3, horas.size)
        assertTrue(horas[0].sinDatos)
        with(horas[1]) {
            assertNull(temperaturaCelsius)
            assertNull(probabilidadPrecipitacion)
            assertNull("2.5 no es un código WMO", codigoWmo)
            assertNull(vientoKmH)
        }
        with(horas[2]) {
            assertEquals(4.5, temperaturaCelsius!!, 0.0)
            assertEquals(55, probabilidadPrecipitacion)
            assertNull(codigoWmo)
            assertEquals(0.0, vientoKmH!!, 0.0)
        }
    }

    @Test
    fun arreglosDeTamanoIncompatibleSonRespuestaInvalida() = runBlocking {
        server.enqueue(MockResponse().setBody(fixture("forecast_ok.json").replace("[9.4, 12.1, 10.8]", "[9.4, 12.1]")))
        assertEquals(invalida, source().obtenerPronostico(-16.5, -68.1))
    }

    @Test
    fun horasInvalidasODuplicadasSonRespuestaInvalida() = runBlocking {
        server.enqueue(MockResponse().setBody(fixture("forecast_ok.json").replace("2026-12-03T19:00", "ayer")))
        server.enqueue(MockResponse().setBody(fixture("forecast_ok.json").replace("2026-12-03T19:00", "2026-12-03T17:00")))
        val source = source()
        assertEquals(invalida, source.obtenerPronostico(-16.5, -68.1))
        assertEquals(invalida, source.obtenerPronostico(-16.5, -68.1))
    }

    @Test
    fun unidadesOZonaDistintasALasSolicitadasSonRespuestaInvalida() = runBlocking {
        server.enqueue(MockResponse().setBody(fixture("forecast_ok.json").replace("\"°C\"", "\"°F\"")))
        server.enqueue(MockResponse().setBody(fixture("forecast_ok.json").replace("\"km/h\"", "\"m/s\"")))
        server.enqueue(MockResponse().setBody(fixture("forecast_ok.json").replace("\"America/La_Paz\"", "\"GMT\"")))
        val source = source()
        repeat(3) { assertEquals(invalida, source.obtenerPronostico(-16.5, -68.1)) }
    }

    @Test
    fun jsonMalformadoObjetoVacioOSinVariablesSonRespuestaInvalida() = runBlocking {
        server.enqueue(MockResponse().setBody("""{"timezone":"America/La_Paz","hourly":{"time":[!]}}"""))
        server.enqueue(MockResponse().setBody("{}"))
        server.enqueue(MockResponse().setBody("""{"timezone":"America/La_Paz","hourly":{"time":["2026-12-03T00:00"]}}"""))
        server.enqueue(MockResponse().setBody("[]"))
        val source = source()
        repeat(4) { assertEquals(invalida, source.obtenerPronostico(-16.5, -68.1)) }
    }

    @Test
    fun erroresHttpSeConviertenEnResultadoError() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(400).setBody(fixture("error_400.json")))
        server.enqueue(MockResponse().setResponseCode(503))
        val source = source()
        assertEquals(Resultado.Error("Open-Meteo devolvió HTTP 400"), source.obtenerPronostico(-16.5, -68.1))
        assertEquals(Resultado.Error("Open-Meteo devolvió HTTP 503"), source.obtenerPronostico(-16.5, -68.1))
    }

    @Test
    fun coordenadasIncorrectasNoLleganALaRed() = runBlocking {
        val source = source()
        val error = Resultado.Error(WeatherRemoteDataSource.ERROR_COORDENADAS)
        assertEquals(error, source.obtenerPronostico(-91.0, -68.1))
        assertEquals(error, source.obtenerPronostico(-16.5, 180.5))
        assertEquals(error, source.obtenerPronostico(Double.NaN, -68.1))
        assertEquals(error, source.obtenerPronostico(-16.5, Double.POSITIVE_INFINITY))
        assertEquals(0, server.requestCount)
    }

    @Test
    fun clasificaErrorDeConexion() = runBlocking {
        val url = MockWebServer().use { it.start(); it.url("/").toString() }
        val api = RetrofitClient.crear(url).create(WeatherApiService::class.java)
        assertEquals(
            Resultado.Error(WeatherRemoteDataSource.ERROR_CONEXION),
            WeatherRemoteDataSource(api).obtenerPronostico(-16.5, -68.1),
        )
    }

    @Test
    fun propagaCancelacion() = runBlocking {
        val api = object : WeatherApiService {
            override suspend fun obtenerPronostico(
                latitude: String, longitude: String, hourly: String, timezone: String,
                forecastDays: Int, temperatureUnit: String, windSpeedUnit: String,
            ): WeatherResponseDto = throw CancellationException("cancelado")
        }
        val error = runCatching { WeatherRemoteDataSource(api).obtenerPronostico(-16.5, -68.1) }.exceptionOrNull()
        assertTrue(error is CancellationException)
    }

    @Test
    fun normalizaCoordenadasDeFormaDeterminista() {
        assertEquals("-16.496,-68.134", CoordenadasOpenMeteo.desde(-16.4956, -68.1336)!!.clave)
        assertEquals("-16.496,-68.134", CoordenadasOpenMeteo.desde(-16.49551, -68.13449)!!.clave)
        assertEquals("0.000,0.000", CoordenadasOpenMeteo.desde(-0.0001, 0.0002)!!.clave)
        assertEquals("90.000,-180.000", CoordenadasOpenMeteo.desde(90.0, -180.0)!!.clave)
        assertEquals("0.000,0.000", CoordenadasOpenMeteo.desde(1.0e-12, -1.0e-12)!!.clave)
        assertNull(CoordenadasOpenMeteo.desde(90.0001, 0.0))
    }

    @Test
    fun cubreTodosLosCodigosWmoDocumentadosPorOpenMeteo() {
        val documentados = listOf(0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67,
            71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 99)
        assertEquals(documentados, CondicionClimatica.entries.map { it.codigoWmo })
        assertNull(CondicionClimatica.desdeCodigo(4))
        assertNull(CondicionClimatica.desdeCodigo(null))
    }

    private fun source() = WeatherRemoteDataSource(
        RetrofitClient.crear(server.url("/").toString()).create(WeatherApiService::class.java),
    )

    private fun fixture(nombre: String): String =
        checkNotNull(javaClass.classLoader?.getResource("fixtures/open-meteo/$nombre")) { nombre }.readText()

    private companion object {
        const val PLAZA_MURILLO_LAT = -16.4956
        const val PLAZA_MURILLO_LON = -68.1336
        val invalida = Resultado.Error(WeatherRemoteDataSource.ERROR_RESPUESTA)
    }
}
