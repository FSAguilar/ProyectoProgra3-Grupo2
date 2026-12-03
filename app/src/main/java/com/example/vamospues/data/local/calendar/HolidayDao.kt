package com.example.vamospues.data.local.calendar

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
abstract class HolidayDao {
    @Query("SELECT * FROM holidays WHERE country = :country AND year = :year ORDER BY date, name")
    abstract fun observarFeriados(country: String, year: Int): Flow<List<HolidayEntity>>

    @Query("SELECT * FROM holidays WHERE country = :country AND date = :date ORDER BY name")
    abstract fun observarPorFecha(country: String, date: String): Flow<List<HolidayEntity>>

    @Query("SELECT * FROM holidays WHERE country = :country AND year = :year ORDER BY date, name")
    abstract suspend fun obtenerFeriados(country: String, year: Int): List<HolidayEntity>

    @Query("SELECT * FROM holiday_cache_state WHERE country = :country AND year = :year")
    abstract suspend fun obtenerEstado(country: String, year: Int): HolidayCacheStateEntity?

    @Query("SELECT * FROM holiday_cache_state WHERE cachedAt < :cutoff")
    protected abstract suspend fun obtenerEstadosCaducados(cutoff: Long): List<HolidayCacheStateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertarFeriados(feriados: List<HolidayEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertarEstado(estado: HolidayCacheStateEntity)

    @Query("DELETE FROM holidays WHERE country = :country AND year = :year")
    protected abstract suspend fun eliminarFeriados(country: String, year: Int)

    @Query("DELETE FROM holiday_cache_state WHERE country = :country AND year = :year")
    protected abstract suspend fun eliminarEstado(country: String, year: Int)

    @Transaction
    open suspend fun reemplazarFeriados(
        feriados: List<HolidayEntity>,
        estado: HolidayCacheStateEntity,
    ) {
        eliminarFeriados(estado.country, estado.year)
        insertarFeriados(feriados)
        insertarEstado(estado)
    }

    @Transaction
    open suspend fun eliminarCaducados(cutoff: Long) {
        obtenerEstadosCaducados(cutoff).forEach { estado ->
            eliminarFeriados(estado.country, estado.year)
            eliminarEstado(estado.country, estado.year)
        }
    }
}
