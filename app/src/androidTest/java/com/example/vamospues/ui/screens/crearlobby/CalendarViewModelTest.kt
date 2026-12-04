package com.example.vamospues.ui.screens.crearlobby

import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vamospues.data.CalendarRepository
import com.example.vamospues.data.local.calendar.CalendarDatabase
import com.example.vamospues.data.remote.calendar.CalendarApiService
import com.example.vamospues.data.remote.calendar.CalendarDateDto
import com.example.vamospues.data.remote.calendar.CalendarHolidayDto
import com.example.vamospues.data.remote.calendar.CalendarMetaDto
import com.example.vamospues.data.remote.calendar.CalendarRemoteDataSource
import com.example.vamospues.data.remote.calendar.CalendarResponseBodyDto
import com.example.vamospues.data.remote.calendar.CalendarResponseDto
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
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
class CalendarViewModelTest {
    private lateinit var database: CalendarDatabase
    private lateinit var modelo: CalendarViewModel
    private val api = ApiDePrueba()
    private val reloj = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC)

    @Before
    fun preparar() {
        val contexto = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(contexto, CalendarDatabase::class.java).build()
        val repository = CalendarRepository(database.holidayDao(), CalendarRemoteDataSource(api, "clave-ficticia"), reloj)
        modelo = CalendarViewModel(repository, reloj)
    }

    @After
    fun cerrar() {
        modelo.viewModelScope.cancel()
        database.close()
    }

    @Test
    fun cambiarDiaDelMismoAnioFiltraRoomSinOtraPeticion() = runBlocking {
        val feriado = LocalDate.of(2026, 1, 1)
        val otroDia = feriado.plusDays(1)
        enMain { modelo.seleccionarFecha(feriado) }
        val primero = esperar { !it.cargando && it.feriados.isNotEmpty() }
        assertEquals("BO", primero.pais)
        assertEquals(EstadoCacheCalendario.VIGENTE, primero.estadoCache)

        enMain { modelo.seleccionarFecha(otroDia) }
        assertTrue(modelo.uiState.value.feriados.isEmpty())
        assertEquals(EstadoCacheCalendario.VIGENTE, modelo.uiState.value.estadoCache)
        enMain { modelo.seleccionarFecha(feriado) }
        assertEquals(feriado, modelo.uiState.value.feriados.single().fecha)
        assertEquals(listOf("BO" to 2026), api.consultas.toList())
    }

    @Test
    fun cambiaDeAnioAunqueLaConsultaAnteriorSigaPendiente() = runBlocking {
        val recibida = CompletableDeferred<Unit>()
        api.consultaDemorada = recibida
        enMain { modelo.seleccionarFecha(LocalDate.of(2026, 1, 1)) }
        withTimeout(5_000) { recibida.await() }

        val nueva = LocalDate.of(2027, 1, 1)
        enMain { modelo.seleccionarAnio(2027); modelo.seleccionarFecha(nueva) }
        val estado = esperar { !it.cargando && it.feriados.isNotEmpty() }
        assertEquals(2027, estado.anioSeleccionado)
        assertEquals(nueva, estado.feriados.single().fecha)
        assertEquals(listOf("BO" to 2026, "BO" to 2027), api.consultas.toList())
    }

    @Test
    fun reintentoOfflineMantieneLosFeriadosGuardados() = runBlocking {
        enMain { modelo.seleccionarFecha(LocalDate.of(2026, 1, 1)) }
        esperar { !it.cargando && it.feriados.isNotEmpty() }
        api.offline = true
        enMain { modelo.reintentar() }

        val estado = esperar { !it.cargando && it.avisoRemoto != null }
        assertEquals(1, estado.feriados.size)
        assertEquals(null, estado.errorLocal)
        assertEquals(EstadoCacheCalendario.VIGENTE, estado.estadoCache)
    }

    private suspend fun enMain(accion: () -> Unit) = withContext(Dispatchers.Main) { accion() }

    private suspend fun esperar(condicion: (CalendarUiState) -> Boolean): CalendarUiState =
        withTimeout(5_000) { modelo.uiState.first(condicion) }

    private class ApiDePrueba : CalendarApiService {
        val consultas = CopyOnWriteArrayList<Pair<String, Int>>()
        @Volatile var consultaDemorada: CompletableDeferred<Unit>? = null
        @Volatile var offline = false

        override suspend fun obtenerFeriados(apiKey: String, country: String, year: Int): CalendarResponseDto {
            consultas.add(country to year)
            if (year == 2026) {
                consultaDemorada?.let { recibida ->
                    recibida.complete(Unit)
                    CompletableDeferred<Unit>().await()
                }
            }
            if (offline) throw IOException("Sin conexión simulada")
            return CalendarResponseDto(
                CalendarMetaDto(200, null, null),
                CalendarResponseBodyDto(
                    listOf(CalendarHolidayDto("Año Nuevo", null, null, CalendarDateDto("$year-01-01", null), null, null)),
                ),
            )
        }
    }
}
