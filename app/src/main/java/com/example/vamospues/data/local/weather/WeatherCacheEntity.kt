package com.example.vamospues.data.local.weather

import androidx.room.Entity
import androidx.room.Index

/**
 * Una hora de pronóstico en caché.
 *
 * - [locationKey]: coordenadas normalizadas a 3 decimales, `"-16.496,-68.134"`
 *   (ver `CoordenadasOpenMeteo`).
 * - [forecastTime]: hora local ISO-8601 sin offset (`2026-12-03T19:00`) en `America/La_Paz`
 *   (UTC−4, sin horario de verano). Es el mismo texto que entrega Open-Meteo con
 *   `timezone=America/La_Paz`, por eso ordena cronológicamente como cadena.
 * - Unidades: °C, %, km/h. Los valores meteorológicos son anulables.
 */
@Entity(
    tableName = "weather_cache",
    primaryKeys = ["locationKey", "forecastTime"],
    indices = [Index("cachedAt")],
)
data class WeatherCacheEntity(
    val locationKey: String,
    val forecastTime: String,
    val latitude: Double,
    val longitude: Double,
    val temperature: Double?,
    val precipitationProbability: Int?,
    val weatherCode: Int?,
    val windSpeed: Double?,
    val cachedAt: Long,
)
