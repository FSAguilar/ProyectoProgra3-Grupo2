package com.example.vamospues.data.local.calendar

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [HolidayEntity::class, HolidayCacheStateEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(CalendarConverters::class)
abstract class CalendarDatabase : RoomDatabase() {
    abstract fun holidayDao(): HolidayDao

    companion object {
        @Volatile
        private var instance: CalendarDatabase? = null

        fun getInstance(context: Context): CalendarDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    CalendarDatabase::class.java,
                    "calendar.db",
                ).build().also { instance = it }
            }
    }
}
