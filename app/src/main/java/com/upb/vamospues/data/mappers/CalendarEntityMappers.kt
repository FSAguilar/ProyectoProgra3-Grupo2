package com.upb.vamospues.data.mappers

import com.upb.vamospues.data.local.calendar.HolidayEntity
import com.upb.vamospues.data.remote.calendar.normalizarPaisCalendarific
import com.upb.vamospues.model.Feriado
import java.time.LocalDate

fun Feriado.toEntity(country: String): HolidayEntity {
    val normalizedCountry = country.normalizarPaisCalendarific()
    val id = buildString {
        for (campo in listOf(normalizedCountry, anio.toString(), fecha.toString(), nombre) + categorias.sorted()) {
            append(campo.length)
            append(':')
            append(campo)
        }
    }
    return HolidayEntity(
        id = id,
        country = normalizedCountry,
        year = anio,
        date = fecha.toString(),
        name = nombre,
        description = descripcion,
        categories = categorias,
    )
}

fun HolidayEntity.toModel(): Feriado = Feriado(
    nombre = name,
    fecha = LocalDate.parse(date),
    descripcion = description,
    pais = country,
    categorias = categories,
    anio = year,
)
