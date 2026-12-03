package com.example.vamospues.data.mappers

import com.example.vamospues.data.remote.location.LocationDto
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
    )
}
