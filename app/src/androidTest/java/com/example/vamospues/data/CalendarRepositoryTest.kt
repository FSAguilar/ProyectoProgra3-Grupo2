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
        assertEquals(1, repository.observarFeriadosPorFecha("BO", java.time.LocalDate.of(2026, 1, 1)).first().size)
    }

    @Test
    fun forceRefreshActualizaLaCache() = runBlocking {
        repository.actualizarFeriados("BO", 2026)
        api.response = response("Feriado actualizado")

        repository.actualizarFeriados("BO", 2026, forceRefresh = true)

        assertEquals(2, api.calls)
        assertEquals("Feriado actualizado", repository.observarFeriados("BO", 2026).first().single().nombre)
    }

    @Test
    fun errorRemotoConservaLaCacheAnterior() = runBlocking {
        repository.actualizarFeriados("BO", 2026)
        api.failure = true

        val result = repository.actualizarFeriados("BO", 2026, forceRefresh = true)

        assertTrue(result is com.example.vamospues.util.Resultado.Error)
        assertEquals("Año Nuevo", repository.observarFeriados("BO", 2026).first().single().nombre)
    }

    private class FakeCalendarApi : CalendarApiService {
        var calls = 0
        var failure = false
        var response = response("Año Nuevo")

        override suspend fun obtenerFeriados(
            apiKey: String,
            country: String,
            year: Int,
        ): CalendarResponseDto {
            calls++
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
