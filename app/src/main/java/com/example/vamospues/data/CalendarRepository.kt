package com.example.vamospues.data

import android.database.sqlite.SQLiteException as AndroidSQLiteException
import androidx.sqlite.SQLiteException
import com.example.vamospues.data.local.calendar.HolidayCacheRow
import com.example.vamospues.data.local.calendar.HolidayCacheStateEntity
import com.example.vamospues.data.local.calendar.HolidayDao
import com.example.vamospues.data.mappers.toEntity
import com.example.vamospues.data.mappers.toModel
import com.example.vamospues.data.remote.calendar.CalendarRemoteDataSource
import com.example.vamospues.data.remote.calendar.CodigoPaisCalendarific
import com.example.vamospues.data.remote.calendar.normalizarPaisCalendarific
import com.example.vamospues.model.Feriado
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.concurrent.ConcurrentHashMap

private val VIGENCIA_MILLIS = Duration.ofDays(7).toMillis()
private val RETENCION_MILLIS = Duration.ofDays(30).toMillis()
private const val ERROR_ROOM = "No se pudo acceder a los feriados guardados."

data class CalendarCache(
    val feriados: List<Feriado> = emptyList(),
    val cachedAt: Long? = null,
    val fullySynced: Boolean = false,
) {
    fun esVigente(ahora: Long): Boolean =
        fullySynced && cachedAt != null && ahora - cachedAt in 0 until VIGENCIA_MILLIS

    fun esRetenida(ahora: Long): Boolean = cachedAt != null && cachedAt > ahora - RETENCION_MILLIS
}

class CalendarRepository(
    private val dao: HolidayDao,
    private val remote: CalendarRemoteDataSource,
    private val clock: Clock = Clock.systemUTC(),
) {
    private data class Consulta(val pais: String, val anio: Int)

    private val enCurso = ConcurrentHashMap<Consulta, CompletableDeferred<Resultado<List<Feriado>>>>()

    /** Observa la caché por año sin activar la red. Una consulta exitosa vacía conserva su timestamp. */
    fun observarFeriados(country: String, year: Int): Flow<Resultado<CalendarCache>> =
        flow<Resultado<CalendarCache>> {
            limpiarCaducados()
            emitAll(dao.observarCache(country.normalizarPaisCalendarific(), year).map { filas ->
                Resultado.Exito(filas.aCache(clock.millis()))
            })
        }.catch { emit(it.aErrorRoom()) }

    fun observarFeriadosPorFecha(country: String, date: LocalDate): Flow<Resultado<CalendarCache>> =
        observarFeriados(country, date.year).map { resultado ->
            when (resultado) {
                is Resultado.Error -> resultado
                is Resultado.Exito -> Resultado.Exito(
                    resultado.datos.copy(feriados = resultado.datos.feriados.filter { it.fecha == date }),
                )
            }
        }

    suspend fun actualizarFeriados(
        country: String,
        year: Int,
        forceRefresh: Boolean = false,
    ): Resultado<List<Feriado>> {
        val consulta = Consulta(country.normalizarPaisCalendarific(), year)
        if (!CodigoPaisCalendarific.matches(consulta.pais) || year !in 1..9999) {
            return Resultado.Error("País o año inválido")
        }

        while (true) {
            currentCoroutineContext().ensureActive()
            val propia = CompletableDeferred<Resultado<List<Feriado>>>()
            val compartida = enCurso.putIfAbsent(consulta, propia)
            if (compartida == null) return ejecutarConsulta(consulta, propia, forceRefresh)
            try {
                return compartida.await()
            } catch (_: CancellationException) {
                // Si solo se canceló quien inició la petición, otro consumidor puede continuar.
                currentCoroutineContext().ensureActive()
            }
        }
    }

    private suspend fun ejecutarConsulta(
        consulta: Consulta,
        respuesta: CompletableDeferred<Resultado<List<Feriado>>>,
        forceRefresh: Boolean,
    ): Resultado<List<Feriado>> {
        try {
            val resultado = try {
                cargar(consulta, forceRefresh)
            } catch (error: Exception) {
                error.aErrorRoom()
            }
            respuesta.complete(resultado)
            return resultado
        } catch (error: Throwable) {
            enCurso.remove(consulta, respuesta)
            respuesta.completeExceptionally(error)
            throw error
        } finally {
            enCurso.remove(consulta, respuesta)
        }
    }

    private suspend fun cargar(consulta: Consulta, forceRefresh: Boolean): Resultado<List<Feriado>> {
        limpiarCaducados()
        val (pais, anio) = consulta
        val cache = dao.obtenerCache(pais, anio).aCache(clock.millis())
        if (!forceRefresh && cache.esVigente(clock.millis())) return Resultado.Exito(cache.feriados)

        return when (val result = remote.obtenerFeriados(pais, anio)) {
            is Resultado.Error -> result
            is Resultado.Exito -> {
                dao.reemplazarFeriados(
                    result.datos.map { it.toEntity(pais) },
                    HolidayCacheStateEntity(pais, anio, clock.millis(), fullySynced = true),
                )
                Resultado.Exito(dao.obtenerCache(pais, anio).aCache(clock.millis()).feriados)
            }
        }
    }

    internal fun esErrorLocal(error: Resultado.Error): Boolean = error.mensaje == ERROR_ROOM

    private suspend fun limpiarCaducados() {
        dao.eliminarCaducados(clock.millis() - RETENCION_MILLIS)
    }

    private fun List<HolidayCacheRow>.aCache(ahora: Long): CalendarCache {
        val estado = firstOrNull()?.takeIf { it.cachedAt > ahora - RETENCION_MILLIS }
            ?: return CalendarCache()
        return CalendarCache(mapNotNull { it.holiday?.toModel() }, estado.cachedAt, estado.fullySynced)
    }

    private fun Throwable.aErrorRoom(): Resultado.Error = when (this) {
        is CancellationException -> throw this
        is AndroidSQLiteException, is SQLiteException, is IllegalStateException, is DateTimeParseException ->
            Resultado.Error(ERROR_ROOM)
        else -> throw this
    }
}
