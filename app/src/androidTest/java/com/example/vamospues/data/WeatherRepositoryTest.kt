package com.example.vamospues.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vamospues.data.local.weather.WeatherDatabase
import com.example.vamospues.data.remote.weather.WeatherRemoteDataSource
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class WeatherRepositoryTest {
    private lateinit var database: WeatherDatabase
    private lateinit var api: FakeWeatherApi
    private val base = Clock.fixed(Instant.parse("2026-12-03T16:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, WeatherDatabase::class.java).build()
        api = FakeWeatherApi()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun repositorio(desplazamiento: Duration = Duration.ZERO) =
        WeatherRepository(database.weatherCacheDao(), WeatherRemoteDataSource(api), Clock.offset(base, desplazamiento))

    @Test
    fun guardaEnRoomYUsaCacheVigenteSinOtraPeticion() = runBlocking {
        val repo = repositorio()
        assertEquals(EstadoCacheClima.SIN_CONSULTA, cache(repo).estado(base.millis()))

        assertTrue(repo.actualizarPronosticos(LAT, LON) is Resultado.Exito)
        assertTrue(repo.actualizarPronosticos(-16.49551, -68.13449) is Resultado.Exito)

        assertEquals("Misma clave normalizada: una sola consulta", 1, api.llamadas)
        assertEquals(listOf("-16.496,-68.134"), api.coordenadasPedidas.toList())
        val cache = cache(repo)
        assertEquals(168, cache.pronosticos.size)
        assertEquals(EstadoCacheClima.VIGENTE, cache.estado(base.millis()))
        val evento = cache.pronosticoPara(LocalDateTime.of(2026, 12, 5, 19, 30), base.millis())
        assertEquals(15.0, (evento as PronosticoEvento.Disponible).pronostico.temperaturaCelsius!!, 0.0)
    }

    @Test
    fun caducaASesentaMinutosYForceRefreshActualiza() = runBlocking {
        repositorio().actualizarPronosticos(LAT, LON)
        api.temperatura = 20.0

        repositorio(Duration.ofMinutes(59)).actualizarPronosticos(LAT, LON)
        assertEquals(1, api.llamadas)
        val tarde = repositorio(Duration.ofMinutes(60))
        tarde.actualizarPronosticos(LAT, LON)
        assertEquals(2, api.llamadas)
        assertEquals(20.0, cache(tarde).pronosticos.first().temperaturaCelsius!!, 0.0)

        tarde.actualizarPronosticos(LAT, LON, forceRefresh = true)
        assertEquals(3, api.llamadas)
    }

    @Test
    fun falloDeRedConservaPronosticoDesactualizado() = runBlocking {
        repositorio().actualizarPronosticos(LAT, LON)
        api.fallo = true
        val desplazamiento = Duration.ofHours(3)
        val repo = repositorio(desplazamiento)

        val resultado = repo.actualizarPronosticos(LAT, LON)

        assertEquals(Resultado.Error(WeatherRemoteDataSource.ERROR_CONEXION), resultado)
        assertTrue(!repo.esErrorLocal(resultado as Resultado.Error))
        val ahora = base.millis() + desplazamiento.toMillis()
        val cache = cache(repo)
        assertEquals(EstadoCacheClima.DESACTUALIZADA, cache.estado(ahora))
        val evento = cache.pronosticoPara(LocalDateTime.of(2026, 12, 4, 10, 0), ahora)
        assertTrue(evento is PronosticoEvento.Disponible && !evento.vigente)
        val fuera = cache.pronosticoPara(LocalDateTime.of(2026, 12, 20, 10, 0), ahora)
        assertEquals(MotivoSinPronostico.FUERA_DE_HORIZONTE, (fuera as PronosticoEvento.NoDisponible).motivo)
    }

    @Test
    fun separaUbicacionesYRespetaRetencionDeSieteDias() = runBlocking {
        val repo = repositorio()
        repo.actualizarPronosticos(LAT, LON)
        repo.actualizarPronosticos(-17.7833, -63.1821)
        assertEquals(2, api.llamadas)
        assertEquals(168, cache(repo, -17.7833, -63.1821).pronosticos.size)

        val caducado = repositorio(Duration.ofDays(7))
        assertEquals("La lectura ya no muestra datos retenidos más de 7 días", null, cache(caducado).cachedAt)
        api.fallo = true
        caducado.actualizarPronosticos(LAT, LON)
        assertNull(database.weatherCacheDao().obtenerEstado("-16.496,-68.134"))
        assertTrue(database.weatherCacheDao().obtenerPronosticos("-17.783,-63.182").isEmpty())
    }

    @Test
    fun respuestaParcialNoSeConsideraVigente() = runBlocking {
        api.horas = 24
        val repo = repositorio()
        repo.actualizarPronosticos(LAT, LON)
        assertEquals(EstadoCacheClima.DESACTUALIZADA, cache(repo).estado(base.millis()))
        repo.actualizarPronosticos(LAT, LON)
        assertEquals(2, api.llamadas)
    }

    @Test
    fun comparteActualizacionesConcurrentesDeLaMismaUbicacion() = runBlocking {
        val liberar = CompletableDeferred<Unit>()
        val iniciada = CompletableDeferred<Unit>()
        api.compuerta = liberar
        api.iniciada = iniciada
        val repo = repositorio()

        val primera = async { repo.actualizarPronosticos(LAT, LON) }
        iniciada.await()
        val segunda = async(start = CoroutineStart.UNDISPATCHED) { repo.actualizarPronosticos(LAT, LON, forceRefresh = true) }
        liberar.complete(Unit)

        assertTrue(primera.await() is Resultado.Exito)
        assertEquals(primera.await(), segunda.await())
        assertEquals(1, api.llamadas)
    }

    @Test
    fun coordenadasInvalidasNoConsultanNiObservan() = runBlocking {
        val repo = repositorio()
        val error = Resultado.Error(WeatherRemoteDataSource.ERROR_COORDENADAS)
        assertEquals(error, repo.actualizarPronosticos(Double.NaN, LON))
        assertEquals(error, repo.observarPronosticos(95.0, LON).first())
        assertEquals(0, api.llamadas)
    }

    @Test
    fun errorDeRoomRevierteYSeDistingueDelRemoto() = runBlocking {
        val repo = repositorio()
        repo.actualizarPronosticos(LAT, LON)
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER rechazar_clima BEFORE INSERT ON weather_cache BEGIN SELECT RAISE(ABORT, 'Fallo'); END",
        )
        api.temperatura = 30.0

        val error = repo.actualizarPronosticos(LAT, LON, forceRefresh = true)

        assertTrue(error is Resultado.Error && repo.esErrorLocal(error))
        assertEquals(15.0, cache(repo).pronosticos.first().temperaturaCelsius!!, 0.0)
    }

    private suspend fun cache(repo: WeatherRepository, lat: Double = LAT, lon: Double = LON) =
        (repo.observarPronosticos(lat, lon).first() as Resultado.Exito).datos

    private companion object {
        const val LAT = -16.4956
        const val LON = -68.1336
    }
}
