package com.example.vamospues.model

import java.time.LocalDateTime
import java.time.ZoneId

/** Zona en la que Open-Meteo expresa las horas del pronóstico y en la que se interpretan los lobbies. */
val ZONA_PRONOSTICO: ZoneId = ZoneId.of("America/La_Paz")

/**
 * Pronóstico de una hora concreta para unas coordenadas.
 *
 * - [fechaHora]: hora local de [ZONA_PRONOSTICO] (sin offset, tal como la entrega Open-Meteo).
 * - [latitud]/[longitud]: coordenadas solicitadas, normalizadas; no la celda del modelo meteorológico.
 * - [temperaturaCelsius]: temperatura a 2 m, en °C.
 * - [probabilidadPrecipitacion]: probabilidad de precipitación en la hora previa, en % (0..100).
 * - [codigoWmo]: código WMO 4677 reconocido; ver [CondicionClimatica].
 * - [vientoKmH]: velocidad del viento a 10 m, en km/h.
 *
 * Los valores meteorológicos son `null` cuando el proveedor no los entrega; nunca se rellenan.
 */
data class Pronostico(
    val fechaHora: LocalDateTime,
    val latitud: Double,
    val longitud: Double,
    val temperaturaCelsius: Double?,
    val probabilidadPrecipitacion: Int?,
    val codigoWmo: Int?,
    val vientoKmH: Double?,
) {
    val condicion: CondicionClimatica? get() = CondicionClimatica.desdeCodigo(codigoWmo)

    /** `true` si no trae ningún valor meteorológico utilizable. */
    val sinDatos: Boolean
        get() = temperaturaCelsius == null && probabilidadPrecipitacion == null &&
            codigoWmo == null && vientoKmH == null
}
