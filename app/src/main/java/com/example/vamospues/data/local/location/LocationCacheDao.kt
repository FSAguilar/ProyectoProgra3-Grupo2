package com.example.vamospues.data.local.location

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
abstract class LocationCacheDao {
    @Query("SELECT * FROM location_cache WHERE queryKey = :queryKey ORDER BY position, placeId")
    abstract fun observarResultados(queryKey: String): Flow<List<LocationCacheEntity>>

    @Query("SELECT * FROM location_cache WHERE queryKey = :queryKey ORDER BY position, placeId")
    abstract suspend fun obtenerResultados(queryKey: String): List<LocationCacheEntity>

    @Transaction
    @Query("SELECT * FROM location_cache_state WHERE queryKey = :queryKey")
    abstract fun observarConsulta(queryKey: String): Flow<LocationCacheSnapshot?>

    @Transaction
    @Query("SELECT * FROM location_cache_state WHERE queryKey = :queryKey")
    abstract suspend fun obtenerConsulta(queryKey: String): LocationCacheSnapshot?

    @Insert
    abstract suspend fun insertarTodos(resultados: List<LocationCacheEntity>)

    @Upsert
    protected abstract suspend fun guardarEstado(estado: LocationCacheStateEntity)

    @Query("DELETE FROM location_cache WHERE queryKey = :queryKey")
    protected abstract suspend fun eliminarResultados(queryKey: String)

    @Query("DELETE FROM location_cache_state WHERE queryKey = :queryKey")
    protected abstract suspend fun eliminarEstado(queryKey: String)

    @Query("DELETE FROM location_cache WHERE cachedAt <= :hasta")
    protected abstract suspend fun eliminarResultadosCaducados(hasta: Long)

    @Query("DELETE FROM location_cache_state WHERE cachedAt <= :hasta")
    protected abstract suspend fun eliminarEstadosCaducados(hasta: Long)

    @Transaction
    open suspend fun reemplazarResultados(
        estado: LocationCacheStateEntity,
        resultados: List<LocationCacheEntity>,
    ) {
        require(resultados.all { it.queryKey == estado.queryKey && it.cachedAt == estado.cachedAt })
        eliminarResultados(estado.queryKey)
        insertarTodos(resultados)
        guardarEstado(estado)
    }

    @Transaction
    open suspend fun eliminarPorConsulta(queryKey: String) {
        eliminarResultados(queryKey)
        eliminarEstado(queryKey)
    }

    @Transaction
    open suspend fun eliminarCaducados(hasta: Long) {
        eliminarResultadosCaducados(hasta)
        eliminarEstadosCaducados(hasta)
    }
}
