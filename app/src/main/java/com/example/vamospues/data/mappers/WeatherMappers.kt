package com.example.vamospues.data.mappers

import com.example.vamospues.data.remote.weather.CoordenadasOpenMeteo
import com.example.vamospues.data.remote.weather.WeatherHourlyUnitsDto
import com.example.vamospues.data.remote.weather.WeatherResponseDto
import com.example.vamospues.model.CondicionClimatica
import com.example.vamospues.model.Pronostico
import com.example.vamospues.model.ZONA_PRONOSTICO
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import kotlin.math.roundToInt

/** Unidades pedidas explícitamente (`temperature_unit=celsius`, `wind_speed_unit=kmh`). */
internal const val UNIDAD_TEMPERATURA = "°C"
internal const val UNIDAD_PRECIPITACION = "%"
internal const val UNIDAD_VIENTO = "km/h"

private val RANGO_TEMPERATURA = -90.0..70.0
private val RANGO_PROBABILIDAD = 0.0..100.0
private val RANGO_VIENTO = 0.0..500.0

/**
 * Convierte la respuesta horaria en una lista ordenada de [Pronostico].
 *
 * Devuelve `null` (respuesta inválida) si falta `hourly.time`, si la zona o las unidades no son las
 * solicitadas, si un arreglo presente no tiene el mismo tamaño que `time`, si alguna hora no es ISO
 * local válida, si hay horas duplicadas o si no llega ninguna variable para horas existentes.
 * Un valor individual nulo, no finito o fuera de rango se conserva como `null`: no se inventa.
 * Un código WMO no documentado por Open-Meteo también queda en `null`.
 */
internal fun WeatherResponseDto.toModel(coordenadas: CoordenadasOpenMeteo): List<Pronostico>? {
    if (timezone != ZONA_PRONOSTICO.id) return null
    if (hourlyUnits?.sonLasSolicitadas() == false) return null

    val horario = hourly ?: return null
    val horas = horario.time ?: return null
    val variables = listOf(
        horario.temperature2m,
        horario.precipitationProbability,
        horario.weatherCode,
        horario.windSpeed10m,
    )
    if (variables.any { it != null && it.size != horas.size }) return null
    if (horas.isNotEmpty() && variables.all { it == null }) return null

    val fechas = horas.map { it?.aFechaHoraLocal() ?: return null }
    if (fechas.toSet().size != fechas.size) return null

    return fechas.mapIndexed { i, fechaHora ->
        Pronostico(
            fechaHora = fechaHora,
            latitud = coordenadas.latitud,
            longitud = coordenadas.longitud,
            temperaturaCelsius = horario.temperature2m?.get(i)?.enRango(RANGO_TEMPERATURA),
            probabilidadPrecipitacion = horario.precipitationProbability?.get(i)
                ?.enRango(RANGO_PROBABILIDAD)?.roundToInt(),
            codigoWmo = horario.weatherCode?.get(i)?.aCodigoWmo(),
            vientoKmH = horario.windSpeed10m?.get(i)?.enRango(RANGO_VIENTO),
        )
    }.sortedBy(Pronostico::fechaHora)
}

private fun WeatherHourlyUnitsDto.sonLasSolicitadas(): Boolean =
    temperature2m.esNuloO(UNIDAD_TEMPERATURA) &&
        precipitationProbability.esNuloO(UNIDAD_PRECIPITACION) &&
        windSpeed10m.esNuloO(UNIDAD_VIENTO)

private fun String?.esNuloO(esperado: String) = this == null || this == esperado

private fun String.aFechaHoraLocal(): LocalDateTime? = try {
    LocalDateTime.parse(trim())
} catch (_: DateTimeParseException) {
    null
}

private fun Double.enRango(rango: ClosedFloatingPointRange<Double>): Double? =
    takeIf { it.isFinite() && it in rango }

private fun Double.aCodigoWmo(): Int? {
    if (!isFinite() || this != Math.floor(this)) return null
    return CondicionClimatica.desdeCodigo(toInt())?.codigoWmo
}
