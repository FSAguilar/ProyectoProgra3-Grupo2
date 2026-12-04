package com.example.vamospues.data.remote.calendar

import com.example.vamospues.BuildConfig
import com.example.vamospues.data.mappers.toModel
import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.model.Feriado
import com.example.vamospues.util.Resultado
import com.google.gson.JsonParseException
import com.google.gson.stream.MalformedJsonException
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.EOFException
import java.io.IOException
import java.util.Locale

internal val CodigoPaisCalendarific = Regex("[A-Z]{2}")
internal fun String.normalizarPaisCalendarific(): String = trim().uppercase(Locale.ROOT)

class CalendarRemoteDataSource(
    private val api: CalendarApiService,
    private val apiKey: String,
) {
    suspend fun obtenerFeriados(country: String, year: Int): Resultado<List<Feriado>> {
        if (apiKey.isBlank()) return Resultado.Error("Falta configurar la clave de Calendarific")
        val pais = country.normalizarPaisCalendarific()
        if (!CodigoPaisCalendarific.matches(pais) || year !in 1..9999) {
            return Resultado.Error("País o año inválido")
        }

        return try {
            val response = api.obtenerFeriados(apiKey, pais, year)
            val codigo = response?.meta?.code ?: return respuestaInvalida()
            if (codigo != 200) return Resultado.Error("Calendarific devolvió el código $codigo")
            val holidays = response.response?.holidays ?: return respuestaInvalida()
            val mapped = holidays.mapNotNull { it?.toModel(year, pais) }
            if (mapped.size != holidays.size) {
                Resultado.Error("Calendarific devolvió un feriado con datos inválidos")
            } else {
                Resultado.Exito(mapped)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: HttpException) {
            Resultado.Error("Calendarific devolvió HTTP ${error.code()}")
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
            Resultado.Error("No se pudo conectar con Calendarific")
        }
    }

    private fun respuestaInvalida() = Resultado.Error("Respuesta inválida de Calendarific")

    companion object {
        private const val BASE_URL = "https://calendarific.com/api/v2/"

        private val servicio by lazy {
            RetrofitClient.crear(BASE_URL).create(CalendarApiService::class.java)
        }

        fun crear(): CalendarRemoteDataSource =
            CalendarRemoteDataSource(servicio, BuildConfig.CALENDARIFIC_API_KEY)
    }
}
