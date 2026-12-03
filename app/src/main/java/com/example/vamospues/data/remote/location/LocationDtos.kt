package com.example.vamospues.data.remote.location

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class LocationResultsDto(
    @SerializedName("results") val results: List<LocationDto?>?,
)

data class LocationDto(
    @SerializedName("place_id") val placeId: String?,
    @SerializedName("formatted") val formatted: String?,
    @SerializedName("name") val name: String?,
    @SerializedName("city") val city: String?,
    @SerializedName("state") val state: String?,
    @SerializedName("country") val country: String?,
    @SerializedName("lat") val lat: JsonElement?,
    @SerializedName("lon") val lon: JsonElement?,
    @SerializedName("datasource") val datasource: LocationAttributionDto? = null,
)

data class LocationAttributionDto(
    @SerializedName("sourcename") val sourceName: String?,
    @SerializedName("attribution") val attribution: String?,
    @SerializedName("license") val license: String?,
    @SerializedName("url") val url: String?,
)
