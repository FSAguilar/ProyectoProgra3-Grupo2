package com.example.vamospues.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.vamospues.data.local.calendar.CalendarDatabase
import com.example.vamospues.data.remote.calendar.CalendarApiService
import com.example.vamospues.data.remote.calendar.CalendarCountryDto
import com.example.vamospues.data.remote.calendar.CalendarDateDto
import com.example.vamospues.data.remote.calendar.CalendarDatePartsDto
import com.example.vamospues.data.remote.calendar.CalendarHolidayDto
import com.example.vamospues.data.remote.calendar.CalendarMetaDto
import com.example.vamospues.data.remote.calendar.CalendarRemoteDataSource
import com.example.vamospues.data.remote.calendar.CalendarResponseBodyDto
import com.example.vamospues.data.remote.calendar.CalendarResponseDto
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class CalendarRepositoryTest {
    private lateinit var database: CalendarDatabase
    private lateinit var api: FakeCalendarApi
    private lateinit var repository: CalendarRepository

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, CalendarDatabase::class.java).build()
        api = FakeCalendarApi()
        repository = CalendarRepository(
            dao = database.holidayDao(),
            remote = CalendarRemoteDataSource(api, "test-key"),
            clock = Clock.fixed(Instant.ofEpochMilli(1_000L), ZoneOffset.UTC),
        )
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun usaCacheFrescaSinLlamarNuevamenteLaRed() = runBlocking {
        repository.actualizarFeriados("bo", 2026)
        val result = repository.actualizarFeriados("BO", 2026)

        assertTrue(result is com.example.vamospues.util.Resultado.Exito)
        assertEquals(1, api.calls)
        assertEquals(1, (repository.observarFeriadosPorFecha("BO", java.time.LocalDate.of(2026, 1, 1)).first() as Resultado.Exito).datos.feriados.size)
    }

    @Test
    fun forceRefreshActualizaLaCache() = runBlocking {
        repository.actualizarFeriados("BO", 2026)
        api.response = response("Feriado actualizado")

        repository.actualizarFeriados("BO", 2026, forceRefresh = true)

        assertEquals(2, api.calls)
        assertEquals("Feriado actualizado", cache().feriados.single().nombre)
    }

    @Test
    fun errorRemotoConservaLaCacheAnterior() = runBlocking {
        repository.actualizarFeriados("BO", 2026)
        api.failure = true

        val result = repository.actualizarFeriados("BO", 2026, forceRefresh = true)

        assertTrue(result is com.example.vamospues.util.Resultado.Error)
        assertEquals("Año Nuevo", cache().feriados.single().nombre)
    }

    @Test
    fun distingueConsultaNuevaDeUnaConsultaVaciaYVigente() = runBlocking {
        assertEquals(null, cache().cachedAt)
        api.response = CalendarResponseDto(CalendarMetaDto(200, null, null), CalendarResponseBodyDto(emptyList()))
        assertEquals(Resultado.Exito(emptyList<Nothing>()), repository.actualizarFeriados("BO", 2026))
        assertTrue(cache().feriados.isEmpty())
        assertTrue(cache().esVigente(1_000L))
        repository.actualizarFeriados("bo", 2026)
        assertEquals(1, api.calls)
    }

    @Test
    fun conservaCacheVencidaAntesDeTreintaDiasYLaPurgaEnElLimite() = runBlocking {
        assertTrue(repository.actualizarFeriados("BO", 2026) is Resultado.Exito)
        api.failure = true
        val baseClock = Clock.fixed(Instant.ofEpochMilli(1_000L), ZoneOffset.UTC)
        val remoto = CalendarRemoteDataSource(api, "test-key")
        val dao = database.holidayDao()
        val desactualizado = CalendarRepository(dao, remoto, Clock.offset(baseClock, Duration.ofDays(7)))
        assertTrue(desactualizado.actualizarFeriados("BO", 2026) is Resultado.Error)
        val conservado = (desactualizado.observarFeriados("BO", 2026).first() as Resultado.Exito).datos
        assertEquals("Año Nuevo", conservado.feriados.single().nombre)
        assertTrue(!conservado.esVigente(1_000L + Duration.ofDays(7).toMillis()))

        val caducado = CalendarRepository(dao, remoto, Clock.offset(baseClock, Duration.ofDays(30)))
        assertTrue(caducado.actualizarFeriados("BO", 2026) is Resultado.Error)
        assertEquals(null, dao.obtenerEstado("BO", 2026))
        assertTrue(dao.obtenerFeriados("BO", 2026).isEmpty())
    }

    @Test
    fun comparteActualizacionesConcurrentesPorPaisYAnioInclusoAnteFallo() = runBlocking {
        val liberar = CompletableDeferred<Unit>()
        val recibida = CompletableDeferred<Unit>()
        api.gate = liberar
        api.started = recibida
        api.failure = true

        val primera = async { repository.actualizarFeriados("BO", 2026) }
        recibida.await()
        val segunda = async(start = CoroutineStart.UNDISPATCHED) {
            repository.actualizarFeriados(" bo ", 2026, forceRefresh = true)
        }
        liberar.complete(Unit)

        val resultado = primera.await()
        assertTrue(resultado is Resultado.Error)
        assertEquals(resultado, segunda.await())
        assertEquals(1, api.calls)
    }

    @Test
    fun errorDeRoomRevierteElCambioYSeDistingueDelRemoto() = runBlocking {
        assertTrue(repository.actualizarFeriados("BO", 2026) is Resultado.Exito)
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER rechazar_feriado BEFORE INSERT ON holidays BEGIN SELECT RAISE(ABORT, 'Fallo'); END",
        )
        api.response = response("Nuevo")
        val error = repository.actualizarFeriados("BO", 2026, forceRefresh = true)
        assertTrue(error is Resultado.Error && repository.esErrorLocal(error))
        assertEquals("Año Nuevo", cache().feriados.single().nombre)
    }

    private suspend fun cache() = (repository.observarFeriados("BO", 2026).first() as Resultado.Exito).datos

    private class FakeCalendarApi : CalendarApiService {
        var calls = 0
        var failure = false
        var gate: CompletableDeferred<Unit>? = null
        var started: CompletableDeferred<Unit>? = null
        var response = response("Año Nuevo")

        override suspend fun obtenerFeriados(
            apiKey: String,
            country: String,
            year: Int,
        ): CalendarResponseDto {
            calls++
            started?.complete(Unit)
            gate?.await()
            if (failure) throw IOException("offline")
            return response
        }
    }

    private companion object {
        fun response(name: String) = CalendarResponseDto(
            meta = CalendarMetaDto(code = 200, errorType = null, errorDetail = null),
            response = CalendarResponseBodyDto(
                holidays = listOf(
                    CalendarHolidayDto(
                        name = name,
                        description = null,
                        country = CalendarCountryDto("bo", "Bolivia"),
                        date = CalendarDateDto("2026-01-01", CalendarDatePartsDto(2026, 1, 1)),
                        type = listOf("National holiday"),
                        primaryType = "Public Holiday",
                    ),
                ),
            ),
        )
    }
}
