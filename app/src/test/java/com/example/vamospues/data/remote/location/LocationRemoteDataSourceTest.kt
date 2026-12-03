package com.example.vamospues.data.remote.location

import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Base64
import java.util.concurrent.TimeUnit

class LocationRemoteDataSourceTest {
    private val servidor = MockWebServer()
    private lateinit var api: LocationApiService
    private lateinit var fuente: LocationRemoteDataSource

    @Before
    fun preparar() {
        servidor.start()
        api = RetrofitClient.crear(servidor.url("/").toString()).create(LocationApiService::class.java)
        fuente = LocationRemoteDataSource(api, api, CLAVE_FICTICIA)
    }

    @After
    fun cerrar() {
        servidor.shutdown()
    }

    @Test
    fun buscarMapeaUbicacionYEnviaFiltroDeBolivia() = runTest {
        responderJson(
            """
            {"results":[{"place_id":"plaza-fixture","formatted":"Plaza Murillo, La Paz, Bolivia",
            "name":"Plaza Murillo","city":"La Paz","state":"La Paz","country":"Bolivia",
            "lat":-16.4956,"lon":-68.1336}]}
            """.trimIndent(),
        )

        val resultado = (fuente.buscar(" Plaza Murillo ") as Resultado.Exito).datos.single()
        assertEquals("plaza-fixture", resultado.placeId)
        assertEquals("Plaza Murillo", resultado.ubicacion.nombreLugar)
        assertEquals("Plaza Murillo, La Paz, Bolivia", resultado.ubicacion.direccion)
        assertEquals(-16.4956, resultado.ubicacion.latitud, 0.0)
        assertEquals(-68.1336, resultado.ubicacion.longitud, 0.0)
        verificarConsulta("/v1/geocode/search", "Plaza Murillo")
    }

    @Test
    fun autocompletarAdmiteOpcionalesAusentesYDescartaCoordenadasInvalidas() = runTest {
        responderJson(
            """
            {"results":[
              {"formatted":"La Paz, Bolivia","lat":-16.5,"lon":-68.1},
              {"city":"Sucre","country":"Bolivia","lat":-19.04,"lon":-65.26},
              {"lat":91,"lon":0},{"lat":0,"lon":-181},{"lat":0},{"lat":1e309,"lon":0},
              {"lat":"NaN","lon":0},{"lat":[],"lon":0},null
            ]}
            """.trimIndent(),
        )

        val resultados = (fuente.autocompletar("La P") as Resultado.Exito).datos
        assertEquals(2, resultados.size)
        assertNull(resultados[0].placeId)
        assertEquals("La Paz, Bolivia", resultados[0].ubicacion.nombreLugar)
        assertEquals("", resultados[0].ubicacion.referencia)
        assertEquals("Sucre, Bolivia", resultados[1].ubicacion.direccion)
        verificarConsulta("/v1/geocode/autocomplete", "La P")
    }

    @Test
    fun resultadosVaciosSonUnExito() = runTest {
        responderJson("""{"results":[]}""")
        assertEquals(Resultado.Exito(emptyList<Nothing>()), fuente.buscar("Sin coincidencias"))
    }

    @Test
    fun respuestaSinContenedorEsUnErrorDeTransformacion() = runTest {
        responderJson("""{"features":[]}""")
        assertEquals(
            Resultado.Error("Geoapify devolvió una respuesta inválida."),
            fuente.buscar("Plaza Murillo"),
        )
    }

    @Test
    fun httpErrorNoExponeElCuerpoDelProveedor() = runTest {
        servidor.enqueue(MockResponse().setResponseCode(503).setBody("Detalle interno"))
        assertEquals(
            Resultado.Error("Geoapify devolvió un error HTTP 503."),
            fuente.buscar("Plaza Murillo"),
        )
    }

    @Test
    fun claveAusenteNoEnviaPeticiones() = runTest {
        val sinClave = LocationRemoteDataSource(api, api, " ")
        assertEquals(
            Resultado.Error("Falta configurar la clave de Geoapify."),
            sinClave.buscar("Plaza Murillo"),
        )
        assertEquals(0, servidor.requestCount)
    }

    @Test
    fun claveInvalidaDevuelveErrorSinExponerLaClave() = runTest {
        servidor.enqueue(MockResponse().setResponseCode(401).setBody(CLAVE_FICTICIA))
        val resultado = fuente.autocompletar("Plaza")
        assertEquals(
            Resultado.Error("Geoapify rechazó la clave o sus permisos (HTTP 401)."),
            resultado,
        )
        verificarConsulta("/v1/geocode/autocomplete", "Plaza")
    }

    @Test
    fun mapaEstaticoDevuelveImagenYUsaLongitudPrimero() = runTest {
        val png = Base64.getDecoder().decode(
            "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+jf2sAAAAASUVORK5CYII=",
        )
        servidor.enqueue(
            MockResponse().setHeader("Content-Type", "image/png").setBody(Buffer().write(png)),
        )
        val plaza = Ubicacion(-16.4956, -68.1336, "Plaza Murillo", "La Paz", "")
        val respuesta = fuente.mapaEstaticoDeLugarPublico(plaza, zoom = 14.5, ancho = 320, alto = 240)
        assertArrayEquals(png, (respuesta as Resultado.Exito).datos)

        val peticion = tomarPeticion()
        val url = requireNotNull(peticion.requestUrl)
        assertEquals("GET", peticion.method)
        assertEquals("/v1/staticmap", url.encodedPath)
        assertEquals("png", url.queryParameter("format"))
        assertEquals("lonlat:-68.1336,-16.4956", url.queryParameter("center"))
        assertEquals("lonlat:-68.1336,-16.4956;type:material;size:42", url.queryParameter("marker"))
        assertEquals("14.5", url.queryParameter("zoom"))
        assertEquals("320", url.queryParameter("width"))
        assertEquals("240", url.queryParameter("height"))
        assertEquals("osm-bright", url.queryParameter("style"))
        assertEquals(CLAVE_FICTICIA, url.queryParameter("apiKey"))
    }

    @Test
    fun mapaEstaticoNoAceptaJsonComoImagen() = runTest {
        responderJson("""{"results":[]}""")
        val plaza = Ubicacion(-16.4956, -68.1336, "Plaza Murillo", "La Paz", "")
        assertTrue(fuente.mapaEstaticoDeLugarPublico(plaza) is Resultado.Error)
    }

    private fun responderJson(json: String) {
        servidor.enqueue(MockResponse().setHeader("Content-Type", "application/json").setBody(json))
    }

    private fun tomarPeticion(): RecordedRequest =
        requireNotNull(servidor.takeRequest(1, TimeUnit.SECONDS))

    private fun verificarConsulta(ruta: String, texto: String) {
        val peticion = tomarPeticion()
        val url = requireNotNull(peticion.requestUrl)
        assertEquals("GET", peticion.method)
        assertEquals(ruta, url.encodedPath)
        assertEquals(texto, url.queryParameter("text"))
        assertEquals("countrycode:bo", url.queryParameter("filter"))
        assertEquals("json", url.queryParameter("format"))
        assertEquals("5", url.queryParameter("limit"))
        assertEquals(CLAVE_FICTICIA, url.queryParameter("apiKey"))
    }

    private companion object {
        const val CLAVE_FICTICIA = "clave-de-prueba-ficticia"
    }
}
