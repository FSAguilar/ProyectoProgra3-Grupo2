package com.example.vamospues.ui.screens.detalle

import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vamospues.data.FakeWeatherApi
import com.example.vamospues.data.WeatherRepository
import com.example.vamospues.data.local.weather.WeatherDatabase
import com.example.vamospues.data.remote.weather.WeatherRemoteDataSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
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
class WeatherViewModelTest {
    private lateinit var database: WeatherDatabase
    private lateinit var modelo: WeatherViewModel
    private val api = FakeWeatherApi()
    /** 2026-12-03 12:00 en La Paz. */
    private val reloj = Clock.fixed(Instant.parse("2026-12-03T16:00:00Z"), ZoneOffset.UTC)

    @Before
    fun preparar() {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(contexto, WeatherDatabase::class.java).build()
        modelo = WeatherViewModel(repositorio(reloj), reloj)
    }

    @After
    fun cerrar() {
        modelo.viewModelScope.cancel()
        database.close()
    }

    private fun repositorio(clock: Clock) =
        WeatherRepository(database.weatherCacheDao(), WeatherRemoteDataSource(api), clock)

    @Test
    fun muestraLaHoraDelEventoYNoRepitePeticionesAlRecomponer() = runBlocking {
        enMain { modelo.cargar(consulta()) }
        val estado = esperar { it is WeatherUiState.ConPronostico && !it.actualizando } as WeatherUiState.ConPronostico

        assertEquals(LocalDateTime.of(2026, 12, 5, 19, 0), estado.pronostico.fechaHora)
        assertEquals(false, estado.desactualizado)
        repeat(3) { enMain { modelo.cargar(consulta()) } }
        assertEquals(1, api.llamadas)
    }

    @Test
    fun fechasFueraDelHorizonteOPasadasNoConsultanLaRed() = runBlocking {
        enMain { modelo.cargar(consulta(LocalDateTime.of(2026, 12, 10, 10, 0))) }
        assertEquals(WeatherUiState.NoDisponible(MotivoClimaNoDisponible.FUERA_DE_HORIZONTE), modelo.uiState.value)
        enMain { modelo.cargar(consulta(LocalDateTime.of(2026, 12, 2, 10, 0))) }
        assertEquals(WeatherUiState.NoDisponible(MotivoClimaNoDisponible.EVENTO_PASADO), modelo.uiState.value)
        assertEquals(0, api.llamadas)
    }

    @Test
    fun ultimoDiaDelHorizonteSiSeConsulta() = runBlocking {
        enMain { modelo.cargar(consulta(LocalDateTime.of(2026, 12, 9, 23, 0))) }
        assertTrue(esperar { it is WeatherUiState.ConPronostico } is WeatherUiState.ConPronostico)
    }

    @Test
    fun lobbyPrivadoNoEnviaCoordenadas() = runBlocking {
        enMain { modelo.cargar(consulta().copy(esPublica = false)) }
        assertEquals(WeatherUiState.NoDisponible(MotivoClimaNoDisponible.UBICACION_PRIVADA), modelo.uiState.value)
        enMain { modelo.reintentar() }
        assertEquals(0, api.llamadas)
    }

    @Test
    fun sinCacheYSinConexionMuestraErrorYReintentarRecupera() = runBlocking {
        api.fallo = true
        enMain { modelo.cargar(consulta()) }
        assertEquals(
            WeatherUiState.Error(WeatherRemoteDataSource.ERROR_CONEXION),
            esperar { it is WeatherUiState.Error },
        )

        api.fallo = false
        enMain { modelo.reintentar() }
        assertTrue(esperar { it is WeatherUiState.ConPronostico && !it.actualizando } is WeatherUiState.ConPronostico)
        assertEquals(2, api.llamadas)
    }

    @Test
    fun conCacheViejaYSinConexionMantieneElPronosticoComoDesactualizado() = runBlocking {
        repositorio(reloj).actualizarPronosticos(LAT, LON)
        api.fallo = true
        val tarde = Clock.offset(reloj, Duration.ofHours(3))
        val otro = WeatherViewModel(repositorio(tarde), tarde)
        try {
            enMain { otro.cargar(consulta()) }
            val estado = withTimeout(5_000) {
                otro.uiState.first { it is WeatherUiState.ConPronostico && it.aviso != null }
            } as WeatherUiState.ConPronostico
            assertTrue(estado.desactualizado)
            assertEquals(WeatherRemoteDataSource.ERROR_CONEXION, estado.aviso)
            assertEquals(reloj.millis(), estado.actualizadoEnMillis)
        } finally {
            otro.viewModelScope.cancel()
        }
    }

    @Test
    fun cambiarDeLobbyDescartaLaConsultaAnterior() = runBlocking {
        val liberar = CompletableDeferred<Unit>()
        val iniciada = CompletableDeferred<Unit>()
        api.compuerta = liberar
        api.iniciada = iniciada
        enMain { modelo.cargar(consulta()) }
        iniciada.await()

        val santaCruz = consulta().copy(latitud = -17.7833, longitud = -63.1821)
        enMain { modelo.cargar(santaCruz) }
        liberar.complete(Unit)

        val estado = esperar { it is WeatherUiState.ConPronostico && !it.actualizando } as WeatherUiState.ConPronostico
        assertEquals(-17.783, estado.pronostico.latitud, 0.0)
        assertTrue(database.weatherCacheDao().obtenerConsulta("-16.496,-68.134") == null)
    }

    @Test
    fun sinConsultaQuedaInactivo() = runBlocking {
        enMain { modelo.cargar(consulta()) }
        enMain { modelo.cargar(null) }
        assertEquals(WeatherUiState.Inactivo, modelo.uiState.value)
    }

    private fun consulta(fechaHora: LocalDateTime = LocalDateTime.of(2026, 12, 5, 19, 30)) =
        ConsultaClima(LAT, LON, fechaHora, esPublica = true)

    private suspend fun enMain(accion: () -> Unit) = withContext(Dispatchers.Main) { accion() }

    private suspend fun esperar(condicion: (WeatherUiState) -> Boolean): WeatherUiState =
        withTimeout(5_000) { modelo.uiState.first(condicion) }

    private companion object {
        const val LAT = -16.4956
        const val LON = -68.1336
    }
}
