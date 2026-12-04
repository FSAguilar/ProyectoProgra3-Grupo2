package com.example.vamospues.data.local.weather

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WeatherDatabaseTest {
    private lateinit var database: WeatherDatabase
    private lateinit var dao: WeatherCacheDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, WeatherDatabase::class.java).build()
        dao = database.weatherCacheDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertaYObservaOrdenadoPorHora() = runBlocking {
        dao.reemplazarPronosticos(estado(LA_PAZ, 10), listOf(fila(LA_PAZ, "2026-12-03T19:00", 10), fila(LA_PAZ, "2026-12-03T18:00", 10)))

        assertEquals(listOf("2026-12-03T18:00", "2026-12-03T19:00"), dao.observarPronosticos(LA_PAZ).first().map { it.forecastTime })
        val snapshot = dao.observarConsulta(LA_PAZ).first()!!
        assertEquals(2, snapshot.rows.size)
        assertEquals("2026-12-03T18:00", snapshot.state.horizonStart)
    }

    @Test
    fun reemplazoEsTransaccionalYSoloAfectaASuUbicacion() = runBlocking {
        dao.reemplazarPronosticos(estado(LA_PAZ, 10), listOf(fila(LA_PAZ, "2026-12-03T18:00", 10)))
        dao.reemplazarPronosticos(estado(SANTA_CRUZ, 10), listOf(fila(SANTA_CRUZ, "2026-12-03T18:00", 10)))

        dao.reemplazarPronosticos(estado(LA_PAZ, 20), listOf(fila(LA_PAZ, "2026-12-03T20:00", 20)))
        assertEquals(listOf("2026-12-03T20:00"), dao.obtenerPronosticos(LA_PAZ).map { it.forecastTime })
        assertEquals(20L, dao.obtenerEstado(LA_PAZ)!!.cachedAt)
        assertEquals(1, dao.obtenerPronosticos(SANTA_CRUZ).size)

        // Una fila duplicada aborta toda la transacción y conserva la versión anterior.
        val duplicada = fila(LA_PAZ, "2026-12-03T21:00", 30)
        val error = runCatching { dao.reemplazarPronosticos(estado(LA_PAZ, 30), listOf(duplicada, duplicada)) }
        assertTrue(error.isFailure)
        assertEquals(listOf("2026-12-03T20:00"), dao.obtenerPronosticos(LA_PAZ).map { it.forecastTime })
        assertEquals(20L, dao.obtenerEstado(LA_PAZ)!!.cachedAt)
    }

    @Test
    fun consultaVaciaGuardaMetadatosSinFilas() = runBlocking {
        dao.reemplazarPronosticos(estado(LA_PAZ, 10).copy(horizonStart = null, horizonEnd = null), emptyList())
        val snapshot = dao.obtenerConsulta(LA_PAZ)!!
        assertTrue(snapshot.rows.isEmpty())
        assertNull(dao.obtenerConsulta(SANTA_CRUZ))
    }

    @Test
    fun eliminaCaducadosYPorUbicacion() = runBlocking {
        dao.reemplazarPronosticos(estado(LA_PAZ, 10), listOf(fila(LA_PAZ, "2026-12-03T18:00", 10)))
        dao.reemplazarPronosticos(estado(SANTA_CRUZ, 50), listOf(fila(SANTA_CRUZ, "2026-12-03T18:00", 50)))

        dao.eliminarCaducados(hasta = 10)
        assertNull(dao.obtenerEstado(LA_PAZ))
        assertTrue(dao.obtenerPronosticos(LA_PAZ).isEmpty())
        assertEquals(1, dao.obtenerPronosticos(SANTA_CRUZ).size)

        dao.eliminarPorUbicacion(SANTA_CRUZ)
        assertNull(dao.obtenerConsulta(SANTA_CRUZ))
    }

    @Test
    fun conservaNulosMeteorologicos() = runBlocking {
        val vacia = fila(LA_PAZ, "2026-12-03T18:00", 10).copy(temperature = null, precipitationProbability = null, weatherCode = null, windSpeed = null)
        dao.reemplazarPronosticos(estado(LA_PAZ, 10), listOf(vacia))
        assertEquals(vacia, dao.obtenerPronosticos(LA_PAZ).single())
    }

    private fun estado(key: String, cachedAt: Long) = WeatherCacheStateEntity(
        locationKey = key, latitude = 0.0, longitude = 0.0, cachedAt = cachedAt, fullySynced = true,
        horizonStart = "2026-12-03T18:00", horizonEnd = "2026-12-03T19:00", timezone = "America/La_Paz",
    )

    private fun fila(key: String, hora: String, cachedAt: Long) = WeatherCacheEntity(
        locationKey = key, forecastTime = hora, latitude = 0.0, longitude = 0.0,
        temperature = 12.5, precipitationProbability = 20, weatherCode = 2, windSpeed = 8.0, cachedAt = cachedAt,
    )

    private companion object {
        const val LA_PAZ = "-16.496,-68.134"
        const val SANTA_CRUZ = "-17.784,-63.182"
    }
}
