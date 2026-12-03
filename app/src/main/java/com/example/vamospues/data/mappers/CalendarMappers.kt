package com.example.vamospues.data.mappers

import com.example.vamospues.data.remote.calendar.CalendarHolidayDto
import com.example.vamospues.model.Feriado
import java.time.LocalDate

fun CalendarHolidayDto.toModel(requestedYear: Int): Feriado? {
    val holidayName = name?.takeIf { it.isNotBlank() } ?: return null
    val holidayDate = date?.iso?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return null
    val holidayCountry = country?.name?.takeIf { it.isNotBlank() }
        ?: country?.id?.takeIf { it.isNotBlank() }
        ?: return null
    val categories = buildList {
        type.orEmpty().filter { it.isNotBlank() }.forEach(::add)
        primaryType?.takeIf { it.isNotBlank() }?.let { if (it !in this) add(it) }
    }

    return Feriado(
        nombre = holidayName,
        fecha = holidayDate,
        descripcion = description,
        pais = holidayCountry,
        categorias = categories,
        anio = requestedYear,
    )
}
