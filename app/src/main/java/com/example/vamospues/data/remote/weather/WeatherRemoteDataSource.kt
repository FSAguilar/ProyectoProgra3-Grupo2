package com.example.vamospues.data.remote.weather

import com.example.vamospues.data.mappers.toModel
import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.model.Pronostico
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.model.ZONA_PRONOSTICO
import com.example.vamospues.util.Resultado
import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.EOFException
import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Coordenadas normalizadas de forma determinista para Open-Meteo y para la clave de caché.
 *
 * Precisión: 3 decimales (≈ 110 m en latitud), redondeo HALF_UP y sin "-0.000". Es más fina que la
 * rejilla de los modelos (1–11 km) y conserva el ajuste por altitud de Open-Meteo, que importa en
 * La Paz, sin enviar al proveedor la posición exacta del lugar.
 */
@ConsistentCopyVisibility
data class CoordenadasOpenMeteo internal constructor(
    val latitudTexto: String,
    val longitudTexto: String,
) {
    val latitud: Double get() = latitudTexto.toDouble()
    val longitud: Double get() = longitudTexto.toDouble()

    /** Clave estable, por ejemplo `-16.496,-68.134`. */
    val clave: String get() = "$latitudTexto,$longitudTexto"

    companion object {
        const val DECIMALES = 3

        /** `null` si las coordenadas no son finitas o están fuera de rango WGS84. */
        fun desde(latitud: Double, longitud: Double): CoordenadasOpenMeteo? {
            if (!latitud.isFinite() || !longitud.isFinite()) return null
            if (latitud !in -90.0..90.0 || longitud !in -180.0..180.0) return null
            return CoordenadasOpenMeteo(latitud.normalizar(), longitud.normalizar())
        }

        private fun Double.normalizar(): String {
            val redondeado = BigDecimal.valueOf(this).setScale(DECIMALES, RoundingMode.HALF_UP)
            return (if (redondeado.signum() == 0) redondeado.abs() else redondeado).toPlainString()
        }
    }
}

class WeatherRemoteDataSource(
    private val api: WeatherApiService,
) {
    suspend fun obtenerPronostico(ubicacion: Ubicacion): Resultado<List<Pronostico>> =
        obtenerPronostico(ubicacion.latitud, ubicacion.longitud)

    suspend fun obtenerPronostico(latitud: Double, longitud: Double): Resultado<List<Pronostico>> {
        val coordenadas = CoordenadasOpenMeteo.desde(latitud, longitud)
            ?: return Resultado.Error(ERROR_COORDENADAS)
        return obtenerPronostico(coordenadas)
    }

    suspend fun obtenerPronostico(coordenadas: CoordenadasOpenMeteo): Resultado<List<Pronostico>> = try {
        val respuesta = api.obtenerPronostico(
            latitude = coordenadas.latitudTexto,
            longitude = coordenadas.longitudTexto,
            hourly = VARIABLES_HORARIAS,
            timezone = ZONA_PRONOSTICO.id,
            forecastDays = DIAS_PRONOSTICO,
            temperatureUnit = "celsius",
            windSpeedUnit = "kmh",
        )
        when {
            respuesta == null -> respuestaInvalida()
            respuesta.error == true -> Resultado.Error("Open-Meteo rechazó la consulta")
            else -> respuesta.toModel(coordenadas)?.let { Resultado.Exito(it) } ?: respuestaInvalida()
        }
    } catch (error: CancellationException) {
        throw error
    } catch (error: HttpException) {
        Resultado.Error("Open-Meteo devolvió HTTP ${error.code()}")
    } catch (_: MalformedJsonException) {
        respuestaInvalida()
    } catch (_: EOFException) {
        respuestaInvalida()
    } catch (_: JsonParseException) {
        respuestaInvalida()
    } catch (_: IllegalStateException) {
        respuestaInvalida()
    } catch (_: NumberFormatException) {
        respuestaInvalida()
    } catch (_: IOException) {
        Resultado.Error(ERROR_CONEXION)
    }

    private fun respuestaInvalida() = Resultado.Error(ERROR_RESPUESTA)

    companion object {
        private const val BASE_URL = "https://api.open-meteo.com/"
        internal const val VARIABLES_HORARIAS =
            "temperature_2m,precipitation_probability,weather_code,wind_speed_10m"

        /** Hoy y los 6 días siguientes, en la zona [ZONA_PRONOSTICO]. */
        const val DIAS_PRONOSTICO = 7

        const val ERROR_COORDENADAS = "Coordenadas inválidas para el pronóstico"
        const val ERROR_CONEXION = "No se pudo conectar con Open-Meteo"
        const val ERROR_RESPUESTA = "Respuesta inválida de Open-Meteo"

        private val servicio: WeatherApiService by lazy {
            RetrofitClient.crear(BASE_URL).create(WeatherApiService::class.java)
        }

        fun crear(): WeatherRemoteDataSource = WeatherRemoteDataSource(servicio)
    }
}
