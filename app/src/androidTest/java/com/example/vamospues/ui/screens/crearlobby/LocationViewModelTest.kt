package com.example.vamospues.ui.screens.crearlobby

import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vamospues.data.LocationQuery
import com.example.vamospues.data.LocationRepository
import com.example.vamospues.data.LocationSearchType
import com.example.vamospues.data.local.location.LocationDatabase
import com.example.vamospues.data.remote.location.LocationApiService
import com.example.vamospues.data.remote.location.LocationDto
import com.example.vamospues.data.remote.location.LocationRemoteDataSource
import com.example.vamospues.data.remote.location.LocationResultsDto
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.util.Resultado
import com.google.gson.JsonPrimitive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.ResponseBody
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
class LocationViewModelTest {
    private lateinit var base: LocationDatabase
    private val modelos = mutableListOf<LocationViewModel>()
    private val api = ApiDePrueba()
    private val reloj = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC)

    @Before
    fun abrirBase() {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        base = Room.inMemoryDatabaseBuilder(contexto, LocationDatabase::class.java).build()
    }

    @After
    fun cerrarBase() {
        modelos.forEach { it.viewModelScope.cancel() }
        base.close()
    }

    @Test
    fun debounceIgnoraConsultasAnterioresYPermiteSeleccionarSinPlaceId() = runBlocking {
        val modelo = modelo()
        withContext(Dispatchers.Main) {
            modelo.editarConsulta("La")
            assertFalse(modelo.uiState.value.cargando)
            modelo.editarConsulta("Plaza antigua")
            modelo.editarConsulta("Plaza Murillo")
        }

        val estado = withTimeout(5_000) {
            modelo.uiState.first { !it.cargando && it.resultados.isNotEmpty() }
        }
        assertEquals(listOf("Plaza Murillo"), api.consultas.toList())
        assertNull(estado.resultados.single().placeId)
        assertEquals(-16.4956, estado.resultados.single().ubicacion.latitud, 0.0)

        withContext(Dispatchers.Main) {
            modelo.seleccionar(estado.resultados.single())
            assertEquals("Plaza Murillo", modelo.uiState.value.seleccionada?.nombreLugar)
            modelo.editarConsulta("Nueva dirección")
            assertNull(modelo.uiState.value.seleccionada)
        }
    }

    @Test
    fun offlineEmiteCacheVencidaYMantieneLaSeleccionDisponible() = runBlocking {
        val query = LocationQuery("Plaza Murillo", LocationSearchType.AUTOCOMPLETADO)
        assertTrue(repositorio(reloj).actualizarUbicaciones(query) is Resultado.Exito)
        api.sinConexion = true
        val modelo = modelo(Clock.offset(reloj, Duration.ofHours(25)))

        withContext(Dispatchers.Main) { modelo.editarConsulta("Plaza Murillo") }
        val local = withTimeout(5_000) { modelo.uiState.first { it.resultados.isNotEmpty() } }
        assertTrue(local.datosLocales)
        assertTrue(local.desactualizados)

        val offline = withTimeout(5_000) { modelo.uiState.first { it.avisoRemoto != null } }
        assertEquals(1, offline.resultados.size)
        assertNull(offline.errorLocal)
        withContext(Dispatchers.Main) {
            modelo.seleccionar(offline.resultados.single())
            assertEquals("Plaza Murillo", modelo.uiState.value.seleccionada?.nombreLugar)
        }
    }

    @Test
    fun privadoCancelaBusquedaYConfirmaCoordenadasSoloEnMemoria() = runBlocking {
        val modelo = modelo()
        withContext(Dispatchers.Main) {
            modelo.editarConsulta("Consulta pública cancelada")
            modelo.cambiarPrivacidad(true)
            modelo.editarConsulta("Dirección privada")
            assertFalse(modelo.confirmarUbicacionPrivada(Ubicacion(91.0, 0.0, "Lugar", "Dirección", "")))
            val privada = Ubicacion(-16.49, -68.13, "Lugar", "Dirección", "")
            assertTrue(modelo.confirmarUbicacionPrivada(privada))
            assertEquals(privada, modelo.uiState.value.seleccionada)
        }
        delay(450)
        assertTrue(api.consultas.isEmpty())
        assertEquals(0, api.mapas)
    }

    @Test
    fun errorDeRoomSeDistingueDeUnFalloDeRed() = runBlocking {
        base.openHelper.writableDatabase.execSQL(
            """
            CREATE TRIGGER rechazar_insert BEFORE INSERT ON location_cache
            BEGIN SELECT RAISE(ABORT, 'Fallo simulado de Room'); END
            """.trimIndent(),
        )
        val modelo = modelo()
        withContext(Dispatchers.Main) { modelo.editarConsulta("Plaza Murillo") }
        val estado = withTimeout(5_000) { modelo.uiState.first { it.errorLocal != null } }
        assertNull(estado.avisoRemoto)
        assertFalse(estado.cargando)
        assertEquals(listOf("Plaza Murillo"), api.consultas.toList())
    }

    private fun modelo(clock: Clock = reloj) =
        LocationViewModel(repositorio(clock), clock).also(modelos::add)

    private fun repositorio(clock: Clock) =
        LocationRepository(base.locationCacheDao(), LocationRemoteDataSource(api, api, "clave-ficticia"), clock)

    private class ApiDePrueba : LocationApiService {
        val consultas = CopyOnWriteArrayList<String>()
        @Volatile var sinConexion = false
        @Volatile var mapas = 0

        override suspend fun buscar(texto: String, apiKey: String): LocationResultsDto =
            error("El formulario usa autocompletado.")

        override suspend fun autocompletar(texto: String, apiKey: String): LocationResultsDto {
            consultas.add(texto)
            if (sinConexion) throw IOException("Sin conexión simulada.")
            return LocationResultsDto(
                listOf(
                    LocationDto(
                        placeId = null,
                        formatted = "Plaza Murillo, La Paz",
                        name = "Plaza Murillo",
                        city = "La Paz",
                        state = "La Paz",
                        country = "Bolivia",
                        lat = JsonPrimitive(-16.4956),
                        lon = JsonPrimitive(-68.1336),
                    ),
                ),
            )
        }

        override suspend fun mapaEstatico(
            centro: String, zoom: Double, ancho: Int, alto: Int,
            estilo: String, marcador: String, apiKey: String,
        ): ResponseBody {
            mapas++
            throw IOException("Mapa sin conexión.")
        }
    }
}
