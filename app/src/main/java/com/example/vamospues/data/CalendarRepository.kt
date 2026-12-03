package com.example.vamospues.data

import com.example.vamospues.data.local.calendar.HolidayCacheStateEntity
import com.example.vamospues.data.local.calendar.HolidayDao
import com.example.vamospues.data.mappers.toEntity
import com.example.vamospues.data.mappers.toModel
import com.example.vamospues.data.remote.calendar.CalendarRemoteDataSource
import com.example.vamospues.model.Feriado
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.LocalDate
import java.time.Duration

class CalendarRepository(
    private val dao: HolidayDao,
    private val remote: CalendarRemoteDataSource,
    private val clock: Clock = Clock.systemUTC(),
) {
    fun observarFeriados(country: String, year: Int): Flow<List<Feriado>> = flow {
        limpiarCaducados()
        emitAll(dao.observarFeriados(country.normalizado(), year).map { rows -> rows.map { it.toModel() } })
    }

    fun observarFeriadosPorFecha(country: String, date: LocalDate): Flow<List<Feriado>> = flow {
        limpiarCaducados()
        emitAll(dao.observarPorFecha(country.normalizado(), date.toString()).map { rows -> rows.map { it.toModel() } })
    }

    suspend fun actualizarFeriados(
        country: String,
        year: Int,
        forceRefresh: Boolean = false,
    ): Resultado<List<Feriado>> {
        val normalizedCountry = country.normalizado()
        limpiarCaducados()
        val now = clock.millis()
        val cached = dao.obtenerEstado(normalizedCountry, year)
        if (!forceRefresh && cached != null && cached.fullySynced && now - cached.cachedAt < FRESHNESS_MILLIS) {
            return Resultado.Exito(dao.obtenerFeriados(normalizedCountry, year).map { it.toModel() })
        }

        return when (val result = remote.obtenerFeriados(normalizedCountry, year)) {
            is Resultado.Error -> result
            is Resultado.Exito -> {
                val entities = result.datos.map { it.toEntity(normalizedCountry) }
                dao.reemplazarFeriados(
                    entities,
                    HolidayCacheStateEntity(normalizedCountry, year, now, fullySynced = true),
                )
                Resultado.Exito(result.datos)
            }
        }
    }

    private suspend fun limpiarCaducados() {
        dao.eliminarCaducados(clock.millis() - MAX_RETENTION_MILLIS)
    }

    private fun String.normalizado() = trim().uppercase()

    private companion object {
        val FRESHNESS_MILLIS = Duration.ofDays(7).toMillis()
        val MAX_RETENTION_MILLIS = Duration.ofDays(30).toMillis()
    }
}
