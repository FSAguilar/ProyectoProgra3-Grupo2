package com.example.vamospues.data.local.calendar

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalendarDatabaseTest {
    private lateinit var database: CalendarDatabase
    private lateinit var dao: HolidayDao

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        database = Room.inMemoryDatabaseBuilder(context, CalendarDatabase::class.java).build()
        dao = database.holidayDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun reemplazaDatosYConsultaPorFecha() = runBlocking {
        val first = holiday("BO", "2026-01-01", "Año Nuevo")
        val second = holiday("BO", "2026-01-01", "Feriado adicional")
        dao.reemplazarFeriados(
            listOf(first, second),
            HolidayCacheStateEntity("BO", 2026, 100L, fullySynced = true),
        )

        val result = dao.observarPorFecha("BO", "2026-01-01").first()

        assertEquals(listOf(first, second), result)
        assertEquals(100L, dao.obtenerEstado("BO", 2026)?.cachedAt)
    }

    @Test
    fun eliminaEstadoYFilasCaducadasEnUnaOperacion() = runBlocking {
        dao.reemplazarFeriados(
            listOf(holiday("BO", "2026-01-01", "Año Nuevo")),
            HolidayCacheStateEntity("BO", 2026, 10L, fullySynced = true),
        )
        dao.eliminarCaducados(11L)

        assertTrue(dao.obtenerFeriados("BO", 2026).isEmpty())
        assertEquals(null, dao.obtenerEstado("BO", 2026))
    }

    private fun holiday(country: String, date: String, name: String) = HolidayEntity(
        id = "$country|$date|$name",
        country = country,
        year = 2026,
        date = date,
        name = name,
        description = null,
        categories = emptyList(),
    )
}
