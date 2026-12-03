package com.example.vamospues.data.local.calendar

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "holidays",
    primaryKeys = ["id"],
    indices = [
        Index(value = ["country", "year", "date"]),
    ],
)
data class HolidayEntity(
    val id: String,
    val country: String,
    val year: Int,
    val date: String,
    val name: String,
    val description: String?,
    val categories: List<String>,
)
