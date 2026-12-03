package com.example.vamospues.data.mappers

import com.example.vamospues.data.local.calendar.HolidayEntity
import com.example.vamospues.model.Feriado
import java.time.LocalDate

fun Feriado.toEntity(country: String): HolidayEntity {
    val normalizedCountry = country.trim().uppercase()
    return HolidayEntity(
        id = listOf(normalizedCountry, anio, fecha, nombre, categorias.joinToString("\u001f")).joinToString("|") {
            it.toString()
        },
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
