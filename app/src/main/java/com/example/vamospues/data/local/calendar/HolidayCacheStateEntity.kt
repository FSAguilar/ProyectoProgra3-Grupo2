package com.example.vamospues.data.local.calendar

import androidx.room.Entity

@Entity(
    tableName = "holiday_cache_state",
    primaryKeys = ["country", "year"],
)
data class HolidayCacheStateEntity(
    val country: String,
    val year: Int,
    val cachedAt: Long,
    val fullySynced: Boolean,
)
