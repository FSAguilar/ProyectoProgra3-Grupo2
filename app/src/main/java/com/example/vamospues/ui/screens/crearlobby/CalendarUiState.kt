package com.example.vamospues.ui.screens.crearlobby

import com.example.vamospues.model.Feriado
import java.time.LocalDate

enum class EstadoCacheCalendario { SIN_CONSULTA, VIGENTE, DESACTUALIZADA }

data class CalendarUiState(
    val pais: String = "BO",
    val fechaSeleccionada: LocalDate? = null,
    val anioSeleccionado: Int? = null,
    val feriados: List<Feriado> = emptyList(),
    val estadoCache: EstadoCacheCalendario = EstadoCacheCalendario.SIN_CONSULTA,
    val cargando: Boolean = false,
    val errorLocal: String? = null,
    val avisoRemoto: String? = null,
)
