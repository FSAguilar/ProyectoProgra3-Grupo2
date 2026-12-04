package com.example.vamospues.data.local.location

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vamospues.data.LocationQuery
import com.example.vamospues.data.LocationRepository
import com.example.vamospues.data.LocationSearchType
import com.example.vamospues.data.remote.location.LocationApiService
import com.example.vamospues.data.remote.location.LocationAttributionDto
import com.example.vamospues.data.remote.location.LocationDto
import com.example.vamospues.data.remote.location.LocationRemoteDataSource
import com.example.vamospues.data.remote.location.LocationResultsDto
import com.example.vamospues.util.Resultado
import com.google.gson.JsonPrimitive
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import okhttp3.ResponseBody
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class LocationDatabaseTest {
    private lateinit var base: LocationDatabase
    private lateinit var dao: LocationCacheDao
    private val api = ApiDePrueba()
    private val reloj = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC)
    private lateinit var repositorio: LocationRepository

    @Before
    fun abrirBase() {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        base = Room.inMemoryDatabaseBuilder(contexto, LocationDatabase::class.java).build()
        dao = base.locationCacheDao()
        repositorio = nuevoRepositorio(reloj)
    }

    @After
    fun cerrarBase() {
        base.close()
    }

    @Test
    fun insercionOrdenadaYFlow() = runBlocking {
        val consulta = "consulta"
        val flow = dao.observarResultados(consulta)
        assertTrue(flow.first().isEmpty())
        val filas = listOf(fila(consulta, "b", 1), fila(consulta, "a", 0))
        val observadas = async { withTimeout(5_000) { flow.first { it.isNotEmpty() } } }
        dao.insertarTodos(filas)
        assertEquals(filas.reversed(), observadas.await())
        assertEquals(filas.reversed(), dao.obtenerResultados(consulta))
    }

    @Test
    fun reemplazoYEliminacionAfectanSoloLaConsultaSeleccionada() = runBlocking {
        guardar("uno", listOf(fila("uno", "compartido")))
        guardar("dos", listOf(fila("dos", "compartido")))

        guardar("uno", listOf(fila("uno", "nuevo", cachedAt = 20)), cachedAt = 20)
        assertEquals(listOf("nuevo"), dao.obtenerResultados("uno").map { it.cacheId })
        assertEquals(listOf("compartido"), dao.obtenerResultados("dos").map { it.cacheId })

        dao.eliminarPorConsulta("uno")
        assertNull(dao.obtenerConsulta("uno"))
        assertTrue(dao.obtenerResultados("uno").isEmpty())
        assertNotNull(dao.obtenerConsulta("dos"))
    }

    @Test
    fun duplicadosReviertenFilasYMetadataDelReemplazo() = runBlocking {
        val anterior = fila("consulta", "anterior")
        guardar("consulta", listOf(anterior))
        val duplicada = fila("consulta", "repetida", cachedAt = 20)

        val error = runCatching {
            guardar("consulta", listOf(duplicada, duplicada.copy(position = 1)), cachedAt = 20)
        }.exceptionOrNull()
        assertTrue(error is SQLiteConstraintException)
        val snapshot = requireNotNull(dao.obtenerConsulta("consulta"))
        assertEquals(listOf(anterior), snapshot.rows)
        assertEquals(10L, snapshot.state.cachedAt)
        assertTrue(snapshot.state.fullySynced)
    }

    @Test
    fun caducidadEliminaFilasYMetadataIncluyendoConsultasVacias() = runBlocking {
        guardar("vieja", listOf(fila("vieja", "a")))
        guardar("vacia", emptyList())
        guardar("reciente", listOf(fila("reciente", "b", cachedAt = 20)), cachedAt = 20)

        dao.eliminarCaducados(hasta = 10)
        assertTrue(dao.obtenerResultados("vieja").isEmpty())
        assertNull(dao.obtenerConsulta("vieja"))
        assertNull(dao.obtenerConsulta("vacia"))
        assertEquals(listOf("b"), dao.obtenerResultados("reciente").map { it.cacheId })
        assertNotNull(dao.obtenerConsulta("reciente"))
    }

    @Test
    fun resultadoVacioVigenteSeReutilizaYSeparaElAutocompletado() = runBlocking {
        val busqueda = LocationQuery("  Plaza   Murillo ")
        val normalizada = LocationQuery("plaza murillo")
        val sugerencias = normalizada.copy(tipo = LocationSearchType.AUTOCOMPLETADO)
        assertNull(observar(repositorio, busqueda).cachedAt)
        assertEquals(Resultado.Exito(emptyList<Nothing>()), repositorio.actualizarUbicaciones(busqueda))
        val vacio = observar(repositorio, normalizada)
        assertTrue(vacio.fullySynced)
        assertTrue(vacio.ubicaciones.isEmpty())
        assertEquals(reloj.millis(), vacio.cachedAt)
        assertEquals(Resultado.Exito(emptyList<Nothing>()), repositorio.actualizarUbicaciones(normalizada))
        assertEquals(1, api.busquedas)

        api.resultados = listOf(lugar("otra"))
        assertTrue(repositorio.actualizarUbicaciones(sugerencias) is Resultado.Exito)
        assertEquals(1, api.autocompletados)
        assertTrue(observar(repositorio, busqueda).ubicaciones.isEmpty())
        assertEquals("otra", observar(repositorio, sugerencias).ubicaciones.single().placeId)
    }

    @Test
    fun falloRemotoConservaCacheVencidaYLaAtribucion() = runBlocking {
        val query = LocationQuery("Plaza Murillo")
        api.resultados = listOf(lugar("a"), lugar("a"), lugar("b"))
        assertTrue(repositorio.actualizarUbicaciones(query) is Resultado.Exito)

        val futuro = nuevoRepositorio(Clock.offset(reloj, Duration.ofHours(24)))
        val anterior = observar(futuro, query)
        assertEquals(listOf("a", "b"), anterior.ubicaciones.map { it.placeId })
        assertFalse(anterior.esVigente(reloj.millis() + Duration.ofHours(24).toMillis()))
        val fuente = anterior.ubicaciones.first().attribution
        assertEquals("© OpenStreetMap contributors", fuente?.text)
        assertEquals("https://www.openstreetmap.org/copyright", fuente?.url)

        api.fallar = true
        assertTrue(futuro.actualizarUbicaciones(query) is Resultado.Error)
        val conservado = observar(futuro, query)
        assertEquals(2, api.busquedas)
        assertEquals(anterior.cachedAt, conservado.cachedAt)
        assertEquals(listOf("a", "b"), conservado.ubicaciones.map { it.placeId })
        assertEquals(fuente, conservado.ubicaciones.first().attribution)
    }

    @Test
    fun forceRefreshConservaResultadosSinIdYMantieneSeparadosAmbosTiposDeIdentidad() = runBlocking {
        val query = LocationQuery("Plaza Murillo")
        api.resultados = listOf(lugar(null))
        assertTrue(repositorio.actualizarUbicaciones(query) is Resultado.Exito)
        val idLocal = dao.obtenerResultados(query.queryKey).single().cacheId
        val distinto = lugar(null).copy(formatted = "Otro lugar", name = "Otro lugar")
        api.resultados = listOf(distinto, lugar(null), lugar(idLocal), lugar(null))

        assertTrue(repositorio.actualizarUbicaciones(query, forceRefresh = true) is Resultado.Exito)
        val guardado = observar(repositorio, query)
        assertEquals(listOf(null, null, idLocal), guardado.ubicaciones.map { it.placeId })
        assertTrue(guardado.fullySynced)
        val idsCache = dao.obtenerResultados(query.queryKey).map { it.cacheId }
        assertEquals(idLocal, idsCache[1])
        assertEquals(3, idsCache.toSet().size)
        assertEquals(2, api.busquedas)
    }

    @Test
    fun refrescoSinRedLimpiaSoloCacheFueraDeRetencion() = runBlocking {
        val antigua = LocationQuery("antigua")
        val reciente = LocationQuery("reciente")
        val vacia = LocationQuery("vacia")
        api.resultados = listOf(lugar("a"))
        repositorio.actualizarUbicaciones(antigua)
        api.resultados = emptyList()
        repositorio.actualizarUbicaciones(vacia)
        api.resultados = listOf(lugar("r"))
        nuevoRepositorio(Clock.offset(reloj, Duration.ofDays(1))).actualizarUbicaciones(reciente)

        val futuro = nuevoRepositorio(Clock.offset(reloj, Duration.ofDays(30)))
        assertNull(observar(futuro, antigua).cachedAt)
        api.fallar = true
        assertTrue(futuro.actualizarUbicaciones(antigua) is Resultado.Error)
        assertTrue(dao.obtenerResultados(antigua.queryKey).isEmpty())
        assertNull(dao.obtenerConsulta(antigua.queryKey))
        assertNull(dao.obtenerConsulta(vacia.queryKey))
        assertEquals("r", observar(futuro, reciente).ubicaciones.single().placeId)
    }

    @Test
    fun errorDeEscrituraDeRoomDevuelveResultadoYRevierteElReemplazo() = runBlocking {
        val query = LocationQuery("Plaza Murillo")
        api.resultados = listOf(lugar("anterior"))
        assertTrue(repositorio.actualizarUbicaciones(query) is Resultado.Exito)
        base.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER rechazar_insert BEFORE INSERT ON location_cache
            BEGIN SELECT RAISE(ABORT, 'Fallo de escritura simulado'); END
            """.trimIndent(),
        )

        api.resultados = listOf(lugar("nuevo"))
        val resultado = repositorio.actualizarUbicaciones(query, forceRefresh = true)
        assertEquals(Resultado.Error("No se pudo acceder a la caché de ubicaciones."), resultado)
        assertEquals("anterior", observar(repositorio, query).ubicaciones.single().placeId)
    }

    @Test
    fun cancelacionSePropagaYConservaCache() = runBlocking {
        val query = LocationQuery("Plaza Murillo")
        api.resultados = listOf(lugar("a"))
        repositorio.actualizarUbicaciones(query)
        api.cancelar = true
        val error = runCatching {
            repositorio.actualizarUbicaciones(query, forceRefresh = true)
        }.exceptionOrNull()
        assertTrue(error is CancellationException)
        assertEquals("a", observar(repositorio, query).ubicaciones.single().placeId)
    }

    private suspend fun observar(repositorio: LocationRepository, query: LocationQuery) =
        (repositorio.observarUbicaciones(query).first() as Resultado.Exito).datos

    private suspend fun guardar(queryKey: String, filas: List<LocationCacheEntity>, cachedAt: Long = 10) {
        dao.reemplazarResultados(LocationCacheStateEntity(queryKey, cachedAt, true), filas)
    }

    private fun nuevoRepositorio(reloj: Clock) =
        LocationRepository(dao, LocationRemoteDataSource(api, api, "clave-ficticia"), reloj)

    private fun fila(queryKey: String, placeId: String, position: Int = 0, cachedAt: Long = 10) =
        LocationCacheEntity(queryKey, placeId, "La Paz", null, "La Paz", -16.49, -68.13, position, cachedAt)

    private fun lugar(id: String?) = LocationDto(
        placeId = id,
        formatted = "Plaza Murillo, La Paz",
        name = "Plaza Murillo",
        city = "La Paz",
        state = "La Paz",
        country = "Bolivia",
        lat = JsonPrimitive(-16.4956),
        lon = JsonPrimitive(-68.1336),
        datasource = LocationAttributionDto(
            "openstreetmap", "© OpenStreetMap contributors", "ODbL",
            "https://www.openstreetmap.org/copyright",
        ),
    )

    private class ApiDePrueba : LocationApiService {
        var resultados = emptyList<LocationDto>()
        var fallar = false
        var cancelar = false
        var busquedas = 0
        var autocompletados = 0

        override suspend fun buscar(texto: String, apiKey: String): LocationResultsDto {
            busquedas++
            return responder()
        }

        override suspend fun autocompletar(texto: String, apiKey: String): LocationResultsDto {
            autocompletados++
            return responder()
        }

        override suspend fun mapaEstatico(
            centro: String, zoom: Double, ancho: Int, alto: Int,
            estilo: String, marcador: String, apiKey: String,
        ): ResponseBody = error("El mapa no participa en estas pruebas.")

        private fun responder(): LocationResultsDto {
            if (cancelar) throw CancellationException("Cancelación simulada.")
            if (fallar) throw IOException("Fallo simulado.")
            return LocationResultsDto(resultados)
        }
    }
}
