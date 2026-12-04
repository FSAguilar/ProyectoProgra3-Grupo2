package com.example.vamospues.ui.screens.detalle

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.vamospues.data.LocationRepository
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.data.VamosPuesDependencias
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MapaDetalleUiState(val ubicacion: Ubicacion, val imagen: ByteArray)

class MapaDetalleViewModel(private val repository: LocationRepository) : ViewModel() {
    private val estado = MutableStateFlow<MapaDetalleUiState?>(null)
    val uiState = estado.asStateFlow()
    private var consulta: Job? = null

    fun cargar(ubicacion: Ubicacion?) {
        consulta?.cancel()
        estado.value = null
        if (ubicacion == null) return
        consulta = viewModelScope.launch {
            val resultado = repository.obtenerMapaEstatico(ubicacion)
            ensureActive()
            if (resultado is Resultado.Exito) estado.value = MapaDetalleUiState(ubicacion, resultado.datos)
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                MapaDetalleViewModel(VamosPuesDependencias.obtener(checkNotNull(this[APPLICATION_KEY])).locationRepository)
            }
        }
    }
}
