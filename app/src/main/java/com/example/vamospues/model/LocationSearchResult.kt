package com.example.vamospues.model

data class LocationSearchResult(
    val placeId: String?,
    val ubicacion: Ubicacion,
    val name: String? = null,
    val city: String? = null,
    val attribution: LocationAttribution? = null,
)

data class LocationAttribution(
    val sourceName: String?,
    val text: String?,
    val license: String?,
    val url: String?,
)
