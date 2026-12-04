package com.example.vamospues.ui.screens.detalle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.vamospues.data.MotivoSinPronostico
import com.example.vamospues.data.PronosticoEvento
import com.example.vamospues.data.VamosPuesDependencias
import com.example.vamospues.data.WeatherCache
import com.example.vamospues.data.WeatherRepository
import com.example.vamospues.data.remote.weather.WeatherRemoteDataSource
import com.example.vamospues.model.ZONA_PRONOSTICO
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.time.Clock

/**
 * Pronóstico de la fecha y hora de un lobby. Observa Room a través de [WeatherRepository] y pide
 * una actualización al cambiar de consulta. Llamar a [cargar] con la misma consulta (por ejemplo,
 * en cada recomposición) no genera peticiones nuevas.
 */
class WeatherViewModel(
    private val repository: WeatherRepository,
    private val reloj: Clock = Clock.systemUTC(),
) : ViewModel() {
    private val estado = MutableStateFlow<WeatherUiState>(WeatherUiState.Inactivo)
    val uiState: StateFlow<WeatherUiState> = estado.asStateFlow()

    private var consultaActual: ConsultaClima? = null
    private var trabajo: Job? = null

    private data class EstadoRed(val actualizando: Boolean, val aviso: String? = null)

    fun cargar(consulta: ConsultaClima?) {
        if (consulta == consultaActual) return
        consultaActual = consulta
        iniciar(consulta, forceRefresh = false)
    }

    fun reintentar() {
        iniciar(consultaActual ?: return, forceRefresh = true)
    }

    private fun iniciar(consulta: ConsultaClima?, forceRefresh: Boolean) {
        trabajo?.cancel()
        trabajo = null
        if (consulta == null) {
            estado.value = WeatherUiState.Inactivo
            return
        }
        motivoSinConsulta(consulta)?.let {
            estado.value = WeatherUiState.NoDisponible(it)
            return
        }

        // Al reintentar se mantiene el pronóstico visible; Room reemite enseguida con "actualizando".
        if (!forceRefresh || estado.value is WeatherUiState.Error) {
            estado.value = WeatherUiState.Cargando
        }
        trabajo = viewModelScope.launch {
            val red = MutableStateFlow(EstadoRed(actualizando = true))
            launch {
                combine(repository.observarPronosticos(consulta.latitud, consulta.longitud), red) { cache, r ->
                    reducir(consulta, cache, r)
                }.collect { nuevo ->
                    if (consulta == consultaActual) estado.value = nuevo
                }
            }
            val resultado = repository.actualizarPronosticos(consulta.latitud, consulta.longitud, forceRefresh)
            red.value = when (resultado) {
                is Resultado.Exito -> EstadoRed(actualizando = false)
                is Resultado.Error -> EstadoRed(actualizando = false, aviso = resultado.mensaje)
            }
        }
    }

    /** Casos que se resuelven sin red: privacidad y fechas que el pronóstico de 7 días no cubre. */
    private fun motivoSinConsulta(consulta: ConsultaClima): MotivoClimaNoDisponible? {
        if (!consulta.esPublica) return MotivoClimaNoDisponible.UBICACION_PRIVADA
        val ahora = reloj.instant().atZone(ZONA_PRONOSTICO).toLocalDateTime()
        val hoy = ahora.toLocalDate()
        val diaEvento = consulta.fechaHoraLocalPronostico.toLocalDate()
        return when {
            consulta.fechaHoraLocalPronostico.isBefore(ahora) -> MotivoClimaNoDisponible.EVENTO_PASADO
            diaEvento.isAfter(hoy.plusDays(WeatherRemoteDataSource.DIAS_PRONOSTICO - 1L)) ->
                MotivoClimaNoDisponible.FUERA_DE_HORIZONTE
            else -> null
        }
    }

    private fun reducir(
        consulta: ConsultaClima,
        cache: Resultado<WeatherCache>,
        red: EstadoRed,
    ): WeatherUiState {
        val datos = when (cache) {
            is Resultado.Error -> return WeatherUiState.Error(cache.mensaje)
            is Resultado.Exito -> cache.datos
        }
        return when (val evento = datos.pronosticoPara(consulta.fechaHoraLocalPronostico, reloj.millis())) {
            PronosticoEvento.SinConsulta ->
                red.aviso?.let(WeatherUiState::Error) ?: if (red.actualizando) WeatherUiState.Cargando
                else WeatherUiState.NoDisponible(MotivoClimaNoDisponible.SIN_DATOS)
            is PronosticoEvento.Disponible -> WeatherUiState.ConPronostico(
                pronostico = evento.pronostico,
                actualizadoEnMillis = evento.cachedAt,
                desactualizado = !evento.vigente,
                actualizando = red.actualizando,
                aviso = red.aviso,
            )
            is PronosticoEvento.NoDisponible -> WeatherUiState.NoDisponible(
                motivo = when (evento.motivo) {
                    MotivoSinPronostico.FUERA_DE_HORIZONTE -> MotivoClimaNoDisponible.FUERA_DE_HORIZONTE
                    MotivoSinPronostico.SIN_DATOS_PARA_LA_HORA -> MotivoClimaNoDisponible.SIN_DATOS
                },
                actualizando = red.actualizando,
                aviso = red.aviso,
            )
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val aplicacion = checkNotNull(this[APPLICATION_KEY])
                WeatherViewModel(VamosPuesDependencias.obtener(aplicacion).weatherRepository)
            }
        }
    }
}
