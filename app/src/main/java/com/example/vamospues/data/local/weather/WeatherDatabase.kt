package com.example.vamospues.data.local.weather

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

/**
 * Caché reconstruible de Open-Meteo, separada de `vamospues.db`: limpiarla nunca toca lobbies.
 * Cambios de esquema futuros requieren migración explícita (sin migración destructiva).
 */
@Database(
    entities = [WeatherCacheEntity::class, WeatherCacheStateEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class WeatherDatabase : RoomDatabase() {
    abstract fun weatherCacheDao(): WeatherCacheDao

    companion object {
        @Volatile
        private var instancia: WeatherDatabase? = null

        fun obtener(context: Context): WeatherDatabase = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(
                context.applicationContext,
                WeatherDatabase::class.java,
                "weather.db",
            ).build().also { instancia = it }
        }
    }
}
