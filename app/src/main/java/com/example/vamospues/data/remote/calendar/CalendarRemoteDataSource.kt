package com.example.vamospues.data.remote.calendar

import com.example.vamospues.data.mappers.toModel
import com.example.vamospues.model.Feriado
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

class CalendarRemoteDataSource(
    private val api: CalendarApiService,
    private val apiKey: String,
) {
    suspend fun obtenerFeriados(
        country: String,
        year: Int,
    ): Resultado<List<Feriado>> {
        if (apiKey.isBlank()) return Resultado.Error("Falta configurar la clave de Calendarific")
        if (country.isBlank() || year !in 1..9999) {
            return Resultado.Error("País o año inválido")
        }

        return try {
            val response = api.obtenerFeriados(apiKey, country, year)
            val holidays = response.response?.holidays
                ?: return Resultado.Error(response.meta?.errorDetail ?: "Respuesta inválida de Calendarific")
            val mapped = holidays.mapNotNull { it.toModel(year) }
            if (mapped.size != holidays.size) {
                Resultado.Error("Calendarific devolvió un feriado con datos inválidos")
            } else {
                Resultado.Exito(mapped)
            }
        } catch (_: IOException) {
            Resultado.Error("No se pudo conectar con Calendarific")
        } catch (error: HttpException) {
            Resultado.Error("Calendarific devolvió HTTP ${error.code()}")
        } catch (error: CancellationException) {
            throw error
        } catch (_: IllegalStateException) {
            Resultado.Error("Respuesta inválida de Calendarific")
        }
    }
}
