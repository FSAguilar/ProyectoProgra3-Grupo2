package com.example.vamospues.data.mappers

import com.example.vamospues.data.local.location.LocationCacheEntity
import com.example.vamospues.data.remote.location.LocationDto
import com.example.vamospues.model.LocationAttribution
import com.example.vamospues.model.LocationSearchResult
import com.example.vamospues.model.Ubicacion
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive

internal fun coordenadasValidas(latitud: Double, longitud: Double): Boolean =
    latitud.isFinite() && longitud.isFinite() &&
        latitud in -90.0..90.0 && longitud in -180.0..180.0

// Validar cada fila sin que una coordenada inválida interrumpa la lectura del resto.
private fun JsonElement?.aCoordenada(): Double? =
    (this as? JsonPrimitive)?.takeIf { it.isNumber }?.asString?.toDoubleOrNull()

internal fun LocationDto.aResultadoBusqueda(): LocationSearchResult? {
    val latitud = lat.aCoordenada() ?: return null
    val longitud = lon.aCoordenada() ?: return null
    if (!coordenadasValidas(latitud, longitud)) return null

    val nombre = name?.trim().orEmpty()
    val direccion = formatted?.trim().orEmpty()
    val localidad = listOfNotNull(city, state, country)
        .map(String::trim)
        .filter(String::isNotEmpty)
        .distinct()
        .joinToString(", ")

    return LocationSearchResult(
        placeId = placeId?.trim()?.takeIf(String::isNotEmpty),
        ubicacion = Ubicacion(
            latitud = latitud,
            longitud = longitud,
            nombreLugar = nombre.ifEmpty { direccion.ifEmpty { localidad } },
            direccion = direccion.ifEmpty { localidad },
            referencia = "",
        ),
        name = nombre.ifEmpty { null },
        city = city?.trim()?.takeIf(String::isNotEmpty),
        attribution = datasource?.let {
            LocationAttribution(it.sourceName, it.attribution, it.license, it.url)
        },
    )
}

internal fun LocationSearchResult.aEntidad(
    queryKey: String,
    position: Int,
    cachedAt: Long,
): LocationCacheEntity? {
    if (!coordenadasValidas(ubicacion.latitud, ubicacion.longitud)) return null
    val idProveedor = placeId?.takeIf(String::isNotBlank)
    val idCache = idProveedor?.let { "geoapify:$it" } ?: idLocal()

    return LocationCacheEntity(
        queryKey = queryKey,
        cacheId = idCache,
        formatted = ubicacion.direccion,
        name = name,
        city = city,
        latitude = ubicacion.latitud,
        longitude = ubicacion.longitud,
        position = position,
        cachedAt = cachedAt,
        sourceName = attribution?.sourceName,
        attribution = attribution?.text,
        license = attribution?.license,
        attributionUrl = attribution?.url,
        providerPlaceId = idProveedor,
    )
}

private fun LocationSearchResult.idLocal(): String = buildString {
    append("local:")
    val campos = listOf(
        (ubicacion.latitud + 0.0).toBits().toString(),
        (ubicacion.longitud + 0.0).toBits().toString(),
        ubicacion.direccion, name, city,
        attribution?.sourceName, attribution?.text, attribution?.license, attribution?.url,
    )
    // La longitud distingue campos nulos, vacíos y textos que contienen separadores.
    for (campo in campos) {
        append(campo?.length ?: -1)
        append(':')
        if (campo != null) append(campo)
    }
}

internal fun LocationCacheEntity.aResultadoBusqueda(): LocationSearchResult = LocationSearchResult(
    placeId = providerPlaceId,
    ubicacion = Ubicacion(latitude, longitude, name ?: formatted, formatted, ""),
    name = name,
    city = city,
    attribution = LocationAttribution(sourceName, attribution, license, attributionUrl)
        .takeIf { sourceName != null || attribution != null || license != null || attributionUrl != null },
)
