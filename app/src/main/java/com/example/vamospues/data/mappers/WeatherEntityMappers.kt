package com.example.vamospues.data.mappers

import com.example.vamospues.data.local.weather.WeatherCacheEntity
import com.example.vamospues.model.Pronostico
import java.time.LocalDateTime

fun Pronostico.toEntity(locationKey: String, cachedAt: Long): WeatherCacheEntity = WeatherCacheEntity(
    locationKey = locationKey,
    forecastTime = fechaHora.toString(),
    latitude = latitud,
    longitude = longitud,
    temperature = temperaturaCelsius,
    precipitationProbability = probabilidadPrecipitacion,
    weatherCode = codigoWmo,
    windSpeed = vientoKmH,
    cachedAt = cachedAt,
)

/** Lanza `DateTimeParseException` si la fila está corrupta; el repositorio lo trata como error de Room. */
fun WeatherCacheEntity.toModel(): Pronostico = Pronostico(
    fechaHora = LocalDateTime.parse(forecastTime),
    latitud = latitude,
    longitud = longitude,
    temperaturaCelsius = temperature,
    probabilidadPrecipitacion = precipitationProbability,
    codigoWmo = weatherCode,
    vientoKmH = windSpeed,
)
