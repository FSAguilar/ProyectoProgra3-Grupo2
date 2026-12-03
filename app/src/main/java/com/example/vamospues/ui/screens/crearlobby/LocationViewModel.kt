package com.example.vamospues.ui.screens.crearlobby

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.vamospues.data.LocationQuery
import com.example.vamospues.data.LocationRepository
import com.example.vamospues.data.LocationSearchType
import com.example.vamospues.data.local.location.LocationDatabase
import com.example.vamospues.data.mappers.coordenadasValidas
import com.example.vamospues.data.remote.location.LocationRemoteDataSource
import com.example.vamospues.model.LocationSearchResult
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock

class LocationViewModel(
    private val repositorio: LocationRepository,
    private val reloj: Clock = Clock.systemUTC(),
) : ViewModel() {
    private val estado = MutableStateFlow(LocationUiState())
    val uiState = estado.asStateFlow()

    private var consultaJob: Job? = null
    private var mapaJob: Job? = null
    private var privado = false

    fun cambiarPrivacidad(esPrivado: Boolean) {
        if (privado == esPrivado) return
        privado = esPrivado
        cancelarTrabajos()
        estado.value = LocationUiState()
    }

    fun editarConsulta(texto: String) {
        cancelarTrabajos()
        if (privado) {
            estado.value = LocationUiState()
            return
        }
        estado.value = LocationUiState(texto = texto)
        if (texto.trim().length >= MINIMO_BUSQUEDA) consultar(texto)
    }

    fun reintentar() {
        val texto = estado.value.texto
        if (!privado && texto.trim().length >= MINIMO_BUSQUEDA) consultar(texto, forceRefresh = true)
    }

    fun seleccionar(resultado: LocationSearchResult) {
        if (privado || resultado !in estado.value.resultados) return
        cancelarTrabajos()
        val lugar = resultado.ubicacion
        estado.value = LocationUiState(
            seleccionada = lugar,
            atribucionSeleccionada = resultado.attribution,
        )
        mapaJob = viewModelScope.launch {
            val mapa = repositorio.obtenerMapaEstatico(lugar)
            ensureActive()
            if (mapa is Resultado.Exito) estado.update { it.copy(mapa = mapa.datos) }
        }
    }

    fun confirmarUbicacionPrivada(ubicacion: Ubicacion): Boolean {
        if (!privado || !coordenadasValidas(ubicacion.latitud, ubicacion.longitud) ||
            ubicacion.nombreLugar.isBlank() || ubicacion.direccion.isBlank()
        ) return false
        estado.value = LocationUiState(seleccionada = ubicacion)
        return true
    }

    private fun consultar(texto: String, forceRefresh: Boolean = false) {
        consultaJob?.cancel()
        estado.update { it.copy(cargando = true, avisoRemoto = null, errorLocal = null) }
        val query = LocationQuery(texto, LocationSearchType.AUTOCOMPLETADO)
        consultaJob = viewModelScope.launch {
            val primeraLectura = CompletableDeferred<Boolean>()
            launch {
                repositorio.observarUbicaciones(query).collect { resultado ->
                    ensureActive()
                    when (resultado) {
                        is Resultado.Exito -> {
                            val cache = resultado.datos
                            estado.update {
                                it.copy(
                                    resultados = cache.ubicaciones,
                                    datosLocales = cache.cachedAt != null,
                                    desactualizados = cache.cachedAt != null && !cache.esVigente(reloj.millis()),
                                    consultaCompletada = it.consultaCompletada || cache.cachedAt != null,
                                    errorLocal = null,
                                )
                            }
                            primeraLectura.complete(true)
                        }
                        is Resultado.Error -> {
                            estado.update { it.copy(errorLocal = resultado.mensaje, cargando = false) }
                            primeraLectura.complete(false)
                        }
                    }
                }
            }

            if (!forceRefresh) delay(400)
            if (!primeraLectura.await()) return@launch
            val actualizacion = repositorio.actualizarUbicaciones(query, forceRefresh)
            ensureActive()
            estado.update { actual ->
                when (actualizacion) {
                    is Resultado.Exito -> actual.copy(cargando = false, consultaCompletada = true)
                    is Resultado.Error -> if (repositorio.esErrorLocal(actualizacion)) {
                        actual.copy(cargando = false, errorLocal = actualizacion.mensaje)
                    } else {
                        actual.copy(cargando = false, avisoRemoto = actualizacion.mensaje)
                    }
                }
            }
        }
    }

    private fun cancelarTrabajos() {
        consultaJob?.cancel()
        mapaJob?.cancel()
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val aplicacion = checkNotNull(this[APPLICATION_KEY])
                LocationViewModel(RepositorioDeUbicaciones.obtener(aplicacion))
            }
        }
    }
}

private object RepositorioDeUbicaciones {
    @Volatile
    private var instancia: LocationRepository? = null

    fun obtener(context: Context): LocationRepository = instancia ?: synchronized(this) {
        instancia ?: LocationRepository(
            LocationDatabase.obtener(context.applicationContext).locationCacheDao(),
            LocationRemoteDataSource.crear(),
        ).also { instancia = it }
    }
}
