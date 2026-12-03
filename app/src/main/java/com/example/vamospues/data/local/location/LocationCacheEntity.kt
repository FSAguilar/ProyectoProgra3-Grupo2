package com.example.vamospues.data.local.location

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "location_cache",
    primaryKeys = ["queryKey", "placeId"],
    indices = [Index("cachedAt")],
)
data class LocationCacheEntity(
    val queryKey: String,
    @ColumnInfo(name = "placeId") val cacheId: String,
    val formatted: String,
    val name: String?,
    val city: String?,
    val latitude: Double,
    val longitude: Double,
    val position: Int,
    val cachedAt: Long,
    val sourceName: String? = null,
    val attribution: String? = null,
    val license: String? = null,
    val attributionUrl: String? = null,
    val providerPlaceId: String? = null,
)
