package com.example.vamospues.data.remote.weather

import com.google.gson.annotations.SerializedName

/**
 * Respuesta de `GET v1/forecast`, verificada contra una consulta real:
 *
 * ```json
 * {"latitude":-16.55536,"longitude":-68.12201,"utc_offset_seconds":-14400,
 *  "timezone":"America/La_Paz","timezone_abbreviation":"GMT-4","elevation":3645.0,
 *  "hourly_units":{"time":"iso8601","temperature_2m":"°C","precipitation_probability":"%",
 *                  "weather_code":"wmo code","wind_speed_10m":"km/h"},
 *  "hourly":{"time":["2026-12-03T00:00",...],"temperature_2m":[...], ...}}
 * ```
 *
 * `latitude`/`longitude` son los de la celda del modelo, no los solicitados. Los errores llegan con
 * HTTP 400 y `{"error":true,"reason":"..."}`. Todos los campos son anulables: Gson no respeta la
 * nulabilidad de Kotlin y el mapper valida antes de crear modelos.
 */
data class WeatherResponseDto(
    @SerializedName("latitude") val latitude: Double?,
    @SerializedName("longitude") val longitude: Double?,
    @SerializedName("timezone") val timezone: String?,
    @SerializedName("utc_offset_seconds") val utcOffsetSeconds: Int?,
    @SerializedName("hourly_units") val hourlyUnits: WeatherHourlyUnitsDto?,
    @SerializedName("hourly") val hourly: WeatherHourlyDto?,
    @SerializedName("error") val error: Boolean?,
    @SerializedName("reason") val reason: String?,
)

data class WeatherHourlyUnitsDto(
    @SerializedName("time") val time: String?,
    @SerializedName("temperature_2m") val temperature2m: String?,
    @SerializedName("precipitation_probability") val precipitationProbability: String?,
    @SerializedName("weather_code") val weatherCode: String?,
    @SerializedName("wind_speed_10m") val windSpeed10m: String?,
)

/** Arreglos paralelos: el índice `i` de cada variable corresponde a `time[i]`. */
data class WeatherHourlyDto(
    @SerializedName("time") val time: List<String?>?,
    @SerializedName("temperature_2m") val temperature2m: List<Double?>?,
    @SerializedName("precipitation_probability") val precipitationProbability: List<Double?>?,
    @SerializedName("weather_code") val weatherCode: List<Double?>?,
    @SerializedName("wind_speed_10m") val windSpeed10m: List<Double?>?,
)
