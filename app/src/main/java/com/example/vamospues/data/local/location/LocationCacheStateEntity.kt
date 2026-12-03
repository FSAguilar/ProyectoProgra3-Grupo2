package com.example.vamospues.data.local.location

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "location_cache_state", indices = [Index("cachedAt")])
data class LocationCacheStateEntity(
    @PrimaryKey val queryKey: String,
    val cachedAt: Long,
    val fullySynced: Boolean,
)

data class LocationCacheSnapshot(
    @Embedded val state: LocationCacheStateEntity,
    @Relation(parentColumn = "queryKey", entityColumn = "queryKey")
    val rows: List<LocationCacheEntity>,
)
