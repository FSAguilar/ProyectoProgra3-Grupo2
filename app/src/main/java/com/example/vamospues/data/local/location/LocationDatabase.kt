package com.example.vamospues.data.local.location

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [LocationCacheEntity::class, LocationCacheStateEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class LocationDatabase : RoomDatabase() {
    abstract fun locationCacheDao(): LocationCacheDao

    companion object {
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE location_cache ADD COLUMN providerPlaceId TEXT")
                db.execSQL("UPDATE location_cache SET providerPlaceId = placeId")
            }
        }

        @Volatile
        private var instancia: LocationDatabase? = null

        fun obtener(context: Context): LocationDatabase = instancia ?: synchronized(this) {
            instancia ?: Room.databaseBuilder(
                context.applicationContext,
                LocationDatabase::class.java,
                "location.db",
            ).addMigrations(MIGRATION_1_2).build().also { instancia = it }
        }
    }
}
