package com.example.vamospues.data.local.weather

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * Metadatos de la última consulta exitosa para una ubicación.
 *
 * Su existencia distingue "consultado" (aunque la respuesta viniera vacía) de "nunca consultado".
 * [cachedAt] (epoch ms) define vigencia y retención. [horizonStart]/[horizonEnd] son la primera y la
 * última hora local entregadas (`null` si la respuesta no traía horas): una fecha de evento fuera de
 * ese rango no tiene pronóstico en caché. [timezone] documenta la zona de `forecastTime`.
 */
@Entity(tableName = "weather_cache_state", indices = [Index("cachedAt")])
data class WeatherCacheStateEntity(
    @PrimaryKey val locationKey: String,
    val latitude: Double,
    val longitude: Double,
    val cachedAt: Long,
    val fullySynced: Boolean,
    val horizonStart: String?,
    val horizonEnd: String?,
    val timezone: String,
)

/** Lectura coherente de metadatos + filas de una ubicación. */
data class WeatherCacheSnapshot(
    @Embedded val state: WeatherCacheStateEntity,
    @Relation(parentColumn = "locationKey", entityColumn = "locationKey")
    val rows: List<WeatherCacheEntity>,
)
