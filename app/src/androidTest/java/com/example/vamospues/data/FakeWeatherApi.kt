package com.example.vamospues.data

import com.example.vamospues.data.remote.weather.WeatherApiService
import com.example.vamospues.data.remote.weather.WeatherHourlyDto
import com.example.vamospues.data.remote.weather.WeatherHourlyUnitsDto
import com.example.vamospues.data.remote.weather.WeatherResponseDto
import kotlinx.coroutines.CompletableDeferred
import java.io.IOException
import java.time.LocalDate
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger

/** API de prueba: genera 7 días × 24 horas desde [desde] con la temperatura indicada. */
class FakeWeatherApi(
    var desde: LocalDate = LocalDate.of(2026, 12, 3),
    var temperatura: Double = 15.0,
) : WeatherApiService {
    private val contador = AtomicInteger()
    val llamadas: Int get() = contador.get()
    val coordenadasPedidas = CopyOnWriteArrayList<String>()

    @Volatile var fallo = false
    @Volatile var horas = 7 * 24
    @Volatile var compuerta: CompletableDeferred<Unit>? = null
    @Volatile var iniciada: CompletableDeferred<Unit>? = null

    override suspend fun obtenerPronostico(
        latitude: String,
        longitude: String,
        hourly: String,
        timezone: String,
        forecastDays: Int,
        temperatureUnit: String,
        windSpeedUnit: String,
    ): WeatherResponseDto {
        contador.incrementAndGet()
        coordenadasPedidas += "$latitude,$longitude"
        iniciada?.complete(Unit)
        compuerta?.await()
        if (fallo) throw IOException("sin conexión")
        val inicio = desde.atStartOfDay()
        val tiempos = (0 until horas).map { inicio.plusHours(it.toLong()).toString() }
        return WeatherResponseDto(
            latitude = latitude.toDouble(),
            longitude = longitude.toDouble(),
            timezone = timezone,
            utcOffsetSeconds = -14_400,
            hourlyUnits = WeatherHourlyUnitsDto("iso8601", "°C", "%", "wmo code", "km/h"),
            hourly = WeatherHourlyDto(
                time = tiempos,
                temperature2m = tiempos.map { temperatura },
                precipitationProbability = tiempos.map { 30.0 },
                weatherCode = tiempos.map { 61.0 },
                windSpeed10m = tiempos.map { 12.0 },
            ),
            error = null,
            reason = null,
        )
    }
}
