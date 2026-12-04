package com.example.vamospues.data

import android.database.sqlite.SQLiteException as AndroidSQLiteException
import androidx.sqlite.SQLiteException
import com.example.vamospues.data.local.weather.WeatherCacheDao
import com.example.vamospues.data.local.weather.WeatherCacheSnapshot
import com.example.vamospues.data.local.weather.WeatherCacheStateEntity
import com.example.vamospues.data.mappers.toEntity
import com.example.vamospues.data.mappers.toModel
import com.example.vamospues.data.remote.weather.CoordenadasOpenMeteo
import com.example.vamospues.data.remote.weather.WeatherRemoteDataSource
import com.example.vamospues.model.Pronostico
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.model.ZONA_PRONOSTICO
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.concurrent.ConcurrentHashMap

/**
 * Política de caché de Open-Meteo (condiciones verificadas en open-meteo.com/en/terms y /en/licence):
 * - API gratuita solo para uso no comercial, sin API Key; límites 600/min, 5 000/h, 10 000/día por IP.
 * - Datos CC BY 4.0: se pueden almacenar; se debe mostrar "Weather data by Open-Meteo.com" con enlace
 *   junto a cada dato presentado ([ATRIBUCION_OPEN_METEO], [URL_OPEN_METEO]).
 * - Los términos no fijan retención máxima. Se adopta:
 *   - Vigencia de [VIGENCIA_PRONOSTICO] (60 min): dentro de ella no se vuelve a llamar a la red.
 *   - Retención de [RETENCION_PRONOSTICO] (7 días = horizonte de `forecast_days`): pasado ese plazo
 *     todas las horas descargadas son pasadas y se purgan filas y metadatos.
 */
val VIGENCIA_PRONOSTICO: Duration = Duration.ofMinutes(60)
val RETENCION_PRONOSTICO: Duration = Duration.ofDays(WeatherRemoteDataSource.DIAS_PRONOSTICO.toLong())

private const val HORAS_COMPLETAS = WeatherRemoteDataSource.DIAS_PRONOSTICO * 24
private const val ERROR_ROOM = "No se pudo acceder al pronóstico guardado."

enum class EstadoCacheClima { SIN_CONSULTA, VIGENTE, DESACTUALIZADA }

enum class MotivoSinPronostico {
    /** La hora del evento no está dentro de las horas descargadas (más allá de 7 días o ya pasada). */
    FUERA_DE_HORIZONTE,

    /** La hora existe, pero el proveedor no entregó ningún valor para ella. */
    SIN_DATOS_PARA_LA_HORA,
}

/** Resultado de buscar en caché el pronóstico de la hora de un evento. Nunca usa otra hora. */
sealed interface PronosticoEvento {
    data object SinConsulta : PronosticoEvento
    data class Disponible(val pronostico: Pronostico, val cachedAt: Long, val vigente: Boolean) : PronosticoEvento
    data class NoDisponible(val motivo: MotivoSinPronostico, val cachedAt: Long, val vigente: Boolean) :
        PronosticoEvento
}

data class WeatherCache(
    val pronosticos: List<Pronostico> = emptyList(),
    val cachedAt: Long? = null,
    val fullySynced: Boolean = false,
    val horizonteInicio: LocalDateTime? = null,
    val horizonteFin: LocalDateTime? = null,
) {
    fun esVigente(ahoraMillis: Long): Boolean =
        fullySynced && cachedAt != null && ahoraMillis - cachedAt in 0 until VIGENCIA_PRONOSTICO.toMillis()

    fun estado(ahoraMillis: Long): EstadoCacheClima = when {
        cachedAt == null -> EstadoCacheClima.SIN_CONSULTA
        esVigente(ahoraMillis) -> EstadoCacheClima.VIGENTE
        else -> EstadoCacheClima.DESACTUALIZADA
    }

    /**
     * Pronóstico de la hora local (America/La_Paz) que contiene [fechaHora]; por ejemplo, 19:30 usa
     * la fila de las 19:00. Si esa hora no está en caché no se sustituye por el clima actual.
     */
    fun pronosticoPara(fechaHora: LocalDateTime, ahoraMillis: Long): PronosticoEvento {
        val guardado = cachedAt ?: return PronosticoEvento.SinConsulta
        val vigente = esVigente(ahoraMillis)
        val hora = fechaHora.truncatedTo(ChronoUnit.HOURS)
        val inicio = horizonteInicio
        val fin = horizonteFin
        if (inicio == null || fin == null || hora.isBefore(inicio) || hora.isAfter(fin)) {
            return PronosticoEvento.NoDisponible(MotivoSinPronostico.FUERA_DE_HORIZONTE, guardado, vigente)
        }
        val pronostico = pronosticos.firstOrNull { it.fechaHora == hora }
            ?.takeUnless(Pronostico::sinDatos)
            ?: return PronosticoEvento.NoDisponible(MotivoSinPronostico.SIN_DATOS_PARA_LA_HORA, guardado, vigente)
        return PronosticoEvento.Disponible(pronostico, guardado, vigente)
    }
}

/**
 * Room es la fuente local de verdad: la UI observa [observarPronosticos] y pide
 * [actualizarPronosticos]. Un fallo remoto conserva la caché anterior.
 */
class WeatherRepository(
    private val dao: WeatherCacheDao,
    private val remote: WeatherRemoteDataSource,
    private val reloj: Clock = Clock.systemUTC(),
) {
    private val enCurso = ConcurrentHashMap<String, CompletableDeferred<Resultado<List<Pronostico>>>>()

    fun observarPronosticos(ubicacion: Ubicacion): Flow<Resultado<WeatherCache>> =
        observarPronosticos(ubicacion.latitud, ubicacion.longitud)

    /** Observa Room sin tráfico de red. Emite [WeatherCache] vacío si nunca se consultó. */
    fun observarPronosticos(latitud: Double, longitud: Double): Flow<Resultado<WeatherCache>> {
        val coordenadas = CoordenadasOpenMeteo.desde(latitud, longitud)
            ?: return flowOf(Resultado.Error(WeatherRemoteDataSource.ERROR_COORDENADAS))
        return dao.observarConsulta(coordenadas.clave)
            .distinctUntilChanged()
            .map<WeatherCacheSnapshot?, Resultado<WeatherCache>> { Resultado.Exito(it.aCache()) }
            .catch { emit(it.aErrorRoom()) }
    }

    suspend fun actualizarPronosticos(
        ubicacion: Ubicacion,
        forceRefresh: Boolean = false,
    ): Resultado<List<Pronostico>> = actualizarPronosticos(ubicacion.latitud, ubicacion.longitud, forceRefresh)

    /**
     * Consulta Open-Meteo si la caché no está vigente (o con [forceRefresh]). Las llamadas
     * concurrentes para la misma ubicación comparten una sola petición.
     */
    suspend fun actualizarPronosticos(
        latitud: Double,
        longitud: Double,
        forceRefresh: Boolean = false,
    ): Resultado<List<Pronostico>> {
        val coordenadas = CoordenadasOpenMeteo.desde(latitud, longitud)
            ?: return Resultado.Error(WeatherRemoteDataSource.ERROR_COORDENADAS)

        while (true) {
            currentCoroutineContext().ensureActive()
            val propia = CompletableDeferred<Resultado<List<Pronostico>>>()
            val compartida = enCurso.putIfAbsent(coordenadas.clave, propia)
                ?: return ejecutarConsulta(coordenadas, propia, forceRefresh)
            try {
                return compartida.await()
            } catch (_: CancellationException) {
                // Si solo se canceló quien inició la petición, este consumidor la reintenta.
                currentCoroutineContext().ensureActive()
            }
        }
    }

    fun esErrorLocal(error: Resultado.Error): Boolean = error.mensaje == ERROR_ROOM

    private suspend fun ejecutarConsulta(
        coordenadas: CoordenadasOpenMeteo,
        respuesta: CompletableDeferred<Resultado<List<Pronostico>>>,
        forceRefresh: Boolean,
    ): Resultado<List<Pronostico>> {
        try {
            val resultado = try {
                cargar(coordenadas, forceRefresh)
            } catch (error: Exception) {
                error.aErrorRoom()
            }
            respuesta.complete(resultado)
            return resultado
        } catch (error: Throwable) {
            respuesta.completeExceptionally(error)
            throw error
        } finally {
            enCurso.remove(coordenadas.clave, respuesta)
        }
    }

    private suspend fun cargar(
        coordenadas: CoordenadasOpenMeteo,
        forceRefresh: Boolean,
    ): Resultado<List<Pronostico>> {
        dao.eliminarCaducados(reloj.millis() - RETENCION_PRONOSTICO.toMillis())
        val cache = dao.obtenerConsulta(coordenadas.clave).aCache()
        if (!forceRefresh && cache.esVigente(reloj.millis())) return Resultado.Exito(cache.pronosticos)

        return when (val remoto = remote.obtenerPronostico(coordenadas)) {
            is Resultado.Error -> remoto
            is Resultado.Exito -> {
                val cachedAt = reloj.millis()
                val horas = remoto.datos.sortedBy { it.fechaHora }
                if (horas.isEmpty()) return Resultado.Error("Open-Meteo no devolvió horas de pronóstico.")
                dao.reemplazarPronosticos(
                    WeatherCacheStateEntity(
                        locationKey = coordenadas.clave,
                        latitude = coordenadas.latitud,
                        longitude = coordenadas.longitud,
                        cachedAt = cachedAt,
                        fullySynced = horas.size == HORAS_COMPLETAS && horas.zipWithNext().all { (anterior, siguiente) ->
                            anterior.fechaHora.plusHours(1) == siguiente.fechaHora
                        },
                        horizonStart = horas.firstOrNull()?.fechaHora?.toString(),
                        horizonEnd = horas.lastOrNull()?.fechaHora?.toString(),
                        timezone = ZONA_PRONOSTICO.id,
                    ),
                    horas.map { it.toEntity(coordenadas.clave, cachedAt) },
                )
                Resultado.Exito(dao.obtenerPronosticos(coordenadas.clave).map { it.toModel() })
            }
        }
    }

    /** Aplica la retención también al leer, aunque la limpieza física ocurra al actualizar. */
    private fun WeatherCacheSnapshot?.aCache(): WeatherCache {
        val retenido = this?.takeIf { it.state.cachedAt > reloj.millis() - RETENCION_PRONOSTICO.toMillis() }
            ?: return WeatherCache()
        return WeatherCache(
            pronosticos = retenido.rows.sortedBy { it.forecastTime }.map { it.toModel() },
            cachedAt = retenido.state.cachedAt,
            fullySynced = retenido.state.fullySynced,
            horizonteInicio = retenido.state.horizonStart?.let(LocalDateTime::parse),
            horizonteFin = retenido.state.horizonEnd?.let(LocalDateTime::parse),
        )
    }

    private fun Throwable.aErrorRoom(): Resultado.Error = when (this) {
        is CancellationException -> throw this
        is AndroidSQLiteException, is SQLiteException, is IllegalStateException, is DateTimeParseException ->
            Resultado.Error(ERROR_ROOM)
        else -> throw this
    }

    companion object {
        const val ATRIBUCION_OPEN_METEO = "Weather data by Open-Meteo.com"
        const val URL_OPEN_METEO = "https://open-meteo.com/"
        const val LICENCIA_OPEN_METEO = "CC BY 4.0"
    }
}
