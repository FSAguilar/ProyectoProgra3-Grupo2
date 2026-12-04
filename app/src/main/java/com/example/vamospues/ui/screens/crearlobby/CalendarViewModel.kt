package com.example.vamospues.ui.screens.crearlobby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.vamospues.data.CalendarCache
import com.example.vamospues.data.CalendarRepository
import com.example.vamospues.data.VamosPuesDependencias
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.LocalDate

class CalendarViewModel(
    private val repository: CalendarRepository,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {
    private val estado = MutableStateFlow(CalendarUiState())
    val uiState = estado.asStateFlow()

    private var cacheAnual = CalendarCache()
    private var consultaActiva: Job? = null

    fun seleccionarFecha(fecha: LocalDate?) {
        if (fecha != null && fecha.year !in 1..9999) return
        if (fecha != null && fecha.year != estado.value.anioSeleccionado) {
            cambiarAnio(fecha.year, fecha)
            return
        }
        val anterior = estado.value
        estado.update { it.copy(fechaSeleccionada = fecha).conCacheAnual() }
        if (fecha != null && anterior.estadoCache == EstadoCacheCalendario.VIGENTE &&
            estado.value.estadoCache != EstadoCacheCalendario.VIGENTE && !anterior.cargando
        ) cargar(fecha.year)
    }

    fun seleccionarAnio(anio: Int) {
        if (anio in 1..9999 && anio != estado.value.anioSeleccionado) cambiarAnio(anio, null)
    }

    fun reintentar() {
        estado.value.anioSeleccionado?.let { cargar(it, forceRefresh = true) }
    }

    private fun cambiarAnio(anio: Int, fecha: LocalDate?) {
        cacheAnual = CalendarCache()
        estado.value = CalendarUiState(fechaSeleccionada = fecha, anioSeleccionado = anio, cargando = true)
        cargar(anio)
    }

    private fun cargar(anio: Int, forceRefresh: Boolean = false) {
        consultaActiva?.cancel()
        estado.update { it.copy(cargando = true, errorLocal = null, avisoRemoto = null) }
        val pais = estado.value.pais
        consultaActiva = viewModelScope.launch {
            val primeraLectura = CompletableDeferred<Boolean>()
            launch {
                repository.observarFeriados(pais, anio).collect { resultado ->
                    ensureActive()
                    when (resultado) {
                        is Resultado.Exito -> {
                            cacheAnual = resultado.datos
                            estado.update { it.copy(errorLocal = null).conCacheAnual() }
                            primeraLectura.complete(true)
                        }
                        is Resultado.Error -> {
                            estado.update { it.copy(cargando = false, errorLocal = resultado.mensaje).conCacheAnual() }
                            primeraLectura.complete(false)
                        }
                    }
                }
            }

            if (!primeraLectura.await()) return@launch
            val resultado = repository.actualizarFeriados(pais, anio, forceRefresh)
            ensureActive()
            estado.update { actual ->
                when (resultado) {
                    is Resultado.Exito -> actual.copy(cargando = false)
                    is Resultado.Error -> if (repository.esErrorLocal(resultado)) {
                        actual.copy(cargando = false, errorLocal = resultado.mensaje)
                    } else {
                        actual.copy(cargando = false, avisoRemoto = resultado.mensaje)
                    }
                }.conCacheAnual()
            }
        }
    }

    private fun CalendarUiState.conCacheAnual(): CalendarUiState {
        val ahora = clock.millis()
        return copy(
            feriados = if (cacheAnual.esRetenida(ahora)) cacheAnual.feriados.filter { it.fecha == fechaSeleccionada }
                else emptyList(),
            estadoCache = when {
                !cacheAnual.esRetenida(ahora) -> EstadoCacheCalendario.SIN_CONSULTA
                cacheAnual.esVigente(ahora) -> EstadoCacheCalendario.VIGENTE
                else -> EstadoCacheCalendario.DESACTUALIZADA
            },
        )
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val aplicacion = checkNotNull(this[APPLICATION_KEY])
                CalendarViewModel(VamosPuesDependencias.obtener(aplicacion).calendarRepository)
            }
        }
    }
}
