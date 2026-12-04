package com.example.vamospues.data.remote.calendar

import retrofit2.http.GET
import retrofit2.http.Query

interface CalendarApiService {
    @GET("holidays")
    suspend fun obtenerFeriados(
        @Query("api_key") apiKey: String,
        @Query("country") country: String,
        @Query("year") year: Int,
    ): CalendarResponseDto?
}
