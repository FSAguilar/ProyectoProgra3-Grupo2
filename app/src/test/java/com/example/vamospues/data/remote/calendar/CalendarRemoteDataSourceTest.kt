package com.example.vamospues.data.remote.calendar

import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class CalendarRemoteDataSourceTest {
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
    fun mapeaRespuestaValidaYConservaCategorias() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(validBody))
        val source = source(apiKey = "test-key")

        val result = source.obtenerFeriados("BO", 2026)

        assertTrue(result is Resultado.Exito)
        val holiday = (result as Resultado.Exito).datos.single()
        assertEquals("Año Nuevo", holiday.nombre)
        assertEquals(LocalDate.of(2026, 1, 1), holiday.fecha)
        assertEquals(listOf("National holiday", "Public Holiday"), holiday.categorias)
        assertEquals("Bolivia", holiday.pais)
        val request = server.takeRequest()
        assertEquals("test-key", request.requestUrl?.queryParameter("api_key"))
        assertEquals("BO", request.requestUrl?.queryParameter("country"))
    }

    @Test
    fun noLlamaLaRedCuandoFaltaLaClave() = runBlocking {
        val source = source(apiKey = "")

        val result = source.obtenerFeriados("BO", 2026)

        assertTrue(result is Resultado.Error)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun rechazaFeriadoConFechaInvalida() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody(validBody.replace("2026-01-01", "fecha")))
        val source = source(apiKey = "test-key")

        val result = source.obtenerFeriados("BO", 2026)

        assertTrue(result is Resultado.Error)
    }

    @Test
    fun convierteErrorHttpEnResultadoError() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(401))
        val source = source(apiKey = "test-key")

        val result = source.obtenerFeriados("BO", 2026)

        assertEquals(Resultado.Error("Calendarific devolvió HTTP 401"), result)
    }

    private fun source(apiKey: String) = CalendarRemoteDataSource(
        api = RetrofitClient.crear(server.url("/api/v2/").toString()).create(CalendarApiService::class.java),
        apiKey = apiKey,
    )

    private companion object {
        const val validBody = """
            {
              "meta": { "code": 200 },
              "response": {
                "holidays": [
                  {
                    "name": "Año Nuevo",
                    "description": "Inicio del año",
                    "country": { "id": "bo", "name": "Bolivia" },
                    "date": {
                      "iso": "2026-01-01",
                      "datetime": { "year": 2026, "month": 1, "day": 1 }
                    },
                    "type": ["National holiday"],
                    "primary_type": "Public Holiday"
                  }
                ]
              }
            }
        """
    }
}
