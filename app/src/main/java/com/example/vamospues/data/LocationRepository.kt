package com.example.vamospues.data

import android.database.sqlite.SQLiteException as AndroidSQLiteException
import androidx.sqlite.SQLiteException
import com.example.vamospues.data.local.location.LocationCacheDao
import com.example.vamospues.data.local.location.LocationCacheSnapshot
import com.example.vamospues.data.local.location.LocationCacheStateEntity
import com.example.vamospues.data.mappers.aEntidad
import com.example.vamospues.data.mappers.aResultadoBusqueda
import com.example.vamospues.data.remote.location.LocationRemoteDataSource
import com.example.vamospues.model.LocationSearchResult
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.Duration

private val VIGENCIA_CACHE = Duration.ofHours(24).toMillis()
private val RETENCION_CACHE = Duration.ofDays(30).toMillis()

data class LocationCache(
    val ubicaciones: List<LocationSearchResult>,
    val cachedAt: Long?,
    val fullySynced: Boolean,
) {
    fun esVigente(ahoraMillis: Long): Boolean =
        fullySynced && cachedAt != null && ahoraMillis - cachedAt in 0 until VIGENCIA_CACHE
}

class LocationRepository(
    private val dao: LocationCacheDao,
    private val fuenteRemota: LocationRemoteDataSource,
    private val reloj: Clock = Clock.systemUTC(),
) {
    private val actualizaciones = Mutex()

    /**
     * Observa Room sin iniciar tráfico. El consumidor solicita la actualización y presenta
     * el crédito de Geoapify, OpenStreetMap y la atribución de origen conservada en cada fila.
     */
    fun observarUbicaciones(query: LocationQuery): Flow<Resultado<LocationCache>> {
        if (query.textoNormalizado.isEmpty()) return flowOf(Resultado.Exito(null.aCache()))
        return dao.observarConsulta(query.queryKey)
            .distinctUntilChanged()
            .map<LocationCacheSnapshot?, Resultado<LocationCache>> { snapshot ->
                val retenido = snapshot?.takeIf { it.state.cachedAt > reloj.millis() - RETENCION_CACHE }
                Resultado.Exito(retenido.aCache())
            }
            .catch { emit(it.aErrorDeCache()) }
    }

    suspend fun actualizarUbicaciones(
        query: LocationQuery,
        forceRefresh: Boolean = false,
    ): Resultado<List<LocationSearchResult>> {
        if (query.textoNormalizado.isEmpty()) return Resultado.Exito(emptyList())

        return try {
            actualizaciones.withLock { actualizarConsulta(query, forceRefresh) }
        } catch (error: Exception) {
            error.aErrorDeCache()
        }
    }

    private suspend fun actualizarConsulta(
        query: LocationQuery,
        forceRefresh: Boolean,
    ): Resultado<List<LocationSearchResult>> {
        // El refresco también mantiene la retención aunque la red no esté disponible.
        dao.eliminarCaducados(reloj.millis() - RETENCION_CACHE)
        val cache = dao.obtenerConsulta(query.queryKey).aCache()
        if (!forceRefresh && cache.esVigente(reloj.millis())) {
            return Resultado.Exito(cache.ubicaciones)
        }

        val remoto = when (query.tipo) {
            LocationSearchType.BUSQUEDA -> fuenteRemota.buscar(query.textoNormalizado)
            LocationSearchType.AUTOCOMPLETADO -> fuenteRemota.autocompletar(query.textoNormalizado)
        }
        return when (remoto) {
            is Resultado.Error -> remoto
            is Resultado.Exito -> {
                val cachedAt = reloj.millis()
                val filas = remoto.datos.mapIndexedNotNull { posicion, resultado ->
                    resultado.aEntidad(query.queryKey, posicion, cachedAt)
                }
                val estado = LocationCacheStateEntity(
                    queryKey = query.queryKey,
                    cachedAt = cachedAt,
                    fullySynced = filas.size == remoto.datos.size,
                )
                dao.reemplazarResultados(estado, filas.distinctBy { it.cacheId })
                Resultado.Exito(dao.obtenerResultados(query.queryKey).map { it.aResultadoBusqueda() })
            }
        }
    }

    internal fun esErrorLocal(error: Resultado.Error): Boolean = error.mensaje == ERROR_CACHE

    private fun Throwable.aErrorDeCache(): Resultado.Error = when (this) {
        is CancellationException -> throw this
        is AndroidSQLiteException, is SQLiteException, is IllegalStateException ->
            Resultado.Error(ERROR_CACHE)
        else -> throw this
    }

    /** Solicita la imagen de un lugar público seleccionado. Los bytes se entregan en memoria. */
    suspend fun obtenerMapaEstatico(
        ubicacionPublica: Ubicacion,
        zoom: Double = 16.0,
        ancho: Int = 600,
        alto: Int = 400,
    ): Resultado<ByteArray> =
        fuenteRemota.mapaEstaticoDeLugarPublico(ubicacionPublica, zoom, ancho, alto)

    private fun LocationCacheSnapshot?.aCache(): LocationCache = LocationCache(
        ubicaciones = this?.rows.orEmpty()
            .sortedBy { it.position }
            .map { it.aResultadoBusqueda() },
        cachedAt = this?.state?.cachedAt,
        fullySynced = this?.state?.fullySynced ?: false,
    )

    companion object {
        private const val ERROR_CACHE = "No se pudo acceder a la caché de ubicaciones."
        const val GEOAPIFY_ATTRIBUTION_URL = "https://www.geoapify.com/"
        const val OPENSTREETMAP_ATTRIBUTION_URL = "https://www.openstreetmap.org/copyright"
    }
}
