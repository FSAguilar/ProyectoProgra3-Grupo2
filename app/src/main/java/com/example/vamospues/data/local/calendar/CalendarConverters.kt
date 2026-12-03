package com.example.vamospues.data.local.calendar

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class CalendarConverters {
    private val gson = Gson()
    private val listType = object : TypeToken<List<String>>() {}.type

    @androidx.room.TypeConverter
    fun categoriasAJson(value: List<String>): String = gson.toJson(value)

    @androidx.room.TypeConverter
    fun jsonACategorias(value: String): List<String> = runCatching {
        gson.fromJson<List<String>>(value, listType) ?: emptyList()
    }.getOrDefault(emptyList())
}
