package com.example.vamospues.data.local.weather

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class WeatherCacheDao {
    @Query("SELECT * FROM weather_cache WHERE locationKey = :locationKey ORDER BY forecastTime")
    abstract fun observarPronosticos(locationKey: String): Flow<List<WeatherCacheEntity>>

    @Query("SELECT * FROM weather_cache WHERE locationKey = :locationKey ORDER BY forecastTime")
    abstract suspend fun obtenerPronosticos(locationKey: String): List<WeatherCacheEntity>

    @Transaction
    @Query("SELECT * FROM weather_cache_state WHERE locationKey = :locationKey")
    abstract fun observarConsulta(locationKey: String): Flow<WeatherCacheSnapshot?>

    @Transaction
    @Query("SELECT * FROM weather_cache_state WHERE locationKey = :locationKey")
    abstract suspend fun obtenerConsulta(locationKey: String): WeatherCacheSnapshot?

    @Query("SELECT * FROM weather_cache_state WHERE locationKey = :locationKey")
    abstract suspend fun obtenerEstado(locationKey: String): WeatherCacheStateEntity?

    @Insert
    abstract suspend fun insertarTodos(pronosticos: List<WeatherCacheEntity>)

    @Upsert
    protected abstract suspend fun guardarEstado(estado: WeatherCacheStateEntity)

    @Query("DELETE FROM weather_cache WHERE locationKey = :locationKey")
    protected abstract suspend fun eliminarFilas(locationKey: String)

    @Query("DELETE FROM weather_cache_state WHERE locationKey = :locationKey")
    protected abstract suspend fun eliminarEstado(locationKey: String)

    @Query("DELETE FROM weather_cache WHERE cachedAt <= :hasta")
    protected abstract suspend fun eliminarFilasCaducadas(hasta: Long)

    @Query("DELETE FROM weather_cache_state WHERE cachedAt <= :hasta")
    protected abstract suspend fun eliminarEstadosCaducados(hasta: Long)

    /** Sustituye filas y metadatos de una sola ubicación en la misma transacción. */
    @Transaction
    open suspend fun reemplazarPronosticos(
        estado: WeatherCacheStateEntity,
        pronosticos: List<WeatherCacheEntity>,
    ) {
        require(pronosticos.all { it.locationKey == estado.locationKey && it.cachedAt == estado.cachedAt })
        eliminarFilas(estado.locationKey)
        insertarTodos(pronosticos)
        guardarEstado(estado)
    }

    @Transaction
    open suspend fun eliminarPorUbicacion(locationKey: String) {
        eliminarFilas(locationKey)
        eliminarEstado(locationKey)
    }

    /** Borra filas y metadatos guardados en o antes de [hasta] (epoch ms). */
    @Transaction
    open suspend fun eliminarCaducados(hasta: Long) {
        eliminarFilasCaducadas(hasta)
        eliminarEstadosCaducados(hasta)
    }
}
