package com.example.vamospues.data.mappers

import com.example.vamospues.data.remote.calendar.CalendarDateDto
import com.example.vamospues.data.remote.calendar.CalendarHolidayDto
import com.example.vamospues.data.remote.calendar.normalizarPaisCalendarific
import com.example.vamospues.model.Feriado
import java.time.DateTimeException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

fun CalendarHolidayDto.toModel(requestedYear: Int, requestedCountry: String): Feriado? {
    val holidayName = name?.trim()?.takeIf(String::isNotEmpty) ?: return null
    val holidayDate = date?.toLocalDate()?.takeIf { it.year == requestedYear } ?: return null
    val countryCode = country?.id?.normalizarPaisCalendarific()?.takeIf(String::isNotEmpty)
    if (countryCode != null && countryCode != requestedCountry) return null

    val categories = (type.orEmpty() + primaryType)
        .mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
        .distinct()

    return Feriado(
        nombre = holidayName,
        fecha = holidayDate,
        descripcion = description?.trim()?.takeIf(String::isNotEmpty),
        pais = requestedCountry,
        categorias = categories,
        anio = requestedYear,
    )
}

private fun CalendarDateDto.toLocalDate(): LocalDate? = try {
    val valor = iso?.trim()?.takeIf(String::isNotEmpty)
    if (valor != null) {
        try {
            LocalDate.parse(valor)
        } catch (_: DateTimeParseException) {
            LocalDate.parse(valor, DateTimeFormatter.ISO_DATE_TIME)
        }
    } else {
        val partes = datetime
        if (partes?.year != null && partes.month != null && partes.day != null) {
            LocalDate.of(partes.year, partes.month, partes.day)
        } else null
    }
} catch (_: DateTimeException) {
    null
}
