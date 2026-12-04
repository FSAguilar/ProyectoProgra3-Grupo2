package com.example.vamospues.data.remote.weather

import retrofit2.http.GET
import retrofit2.http.Query

/**
 * Forecast API de Open-Meteo (https://open-meteo.com/en/docs). Endpoint público, sin API Key,
 * para uso no comercial. Las coordenadas viajan como texto ya normalizado para evitar notación
 * científica y no enviar más precisión de la necesaria.
 */
interface WeatherApiService {
    @GET("v1/forecast")
    suspend fun obtenerPronostico(
        @Query("latitude") latitude: String,
        @Query("longitude") longitude: String,
        @Query("hourly") hourly: String,
        @Query("timezone") timezone: String,
        @Query("forecast_days") forecastDays: Int,
        @Query("temperature_unit") temperatureUnit: String,
        @Query("wind_speed_unit") windSpeedUnit: String,
    ): WeatherResponseDto?
}
