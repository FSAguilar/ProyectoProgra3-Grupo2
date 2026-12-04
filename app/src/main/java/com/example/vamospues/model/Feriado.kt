package com.example.vamospues.model

import java.time.LocalDate

data class Feriado(
    val nombre: String,
    val fecha: LocalDate,
    val descripcion: String?,
    val pais: String,
    val categorias: List<String>,
    val anio: Int,
)
