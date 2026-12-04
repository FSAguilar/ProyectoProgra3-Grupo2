package com.example.vamospues.ui.screens.perfil

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.vamospues.data.IdentidadesDePrueba
import com.example.vamospues.data.VamosPuesDependencias
import com.example.vamospues.data.lobbies.LobbiesRepository
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class IdentidadPruebaViewModel(
    private val identidades: IdentidadesDePrueba,
    private val lobbies: LobbiesRepository,
) : ViewModel() {
    val usuario = identidades.observarUsuarioActual()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val perfil = combine(usuario, lobbies.observarMisLobbies()) { actual, resultado ->
        actual?.let { PerfilUiState.Contenido(it, (resultado as? Resultado.Exito)?.datos.orEmpty()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val mensaje = MutableStateFlow<String?>(null)
    val error = mensaje.asStateFlow()
    private var seleccion: Job? = null

    fun seleccionar(numero: Int) {
        seleccion?.cancel()
        ingreso?.cancel()
        seleccion = viewModelScope.launch {
            mensaje.value = (identidades.seleccionar(numero) as? Resultado.Error)?.mensaje
        }
    }

    private var ingreso: Job? = null

    fun usarInvitacion(lobbyId: String, codigo: String) {
        if (ingreso?.isActive == true) return
        ingreso = viewModelScope.launch {
            mensaje.value = when (val resultado = lobbies.participar(lobbyId, codigo)) {
                is Resultado.Error -> resultado.mensaje
                is Resultado.Exito -> if (resultado.datos == EstadoParticipacion.PENDIENTE) {
                    "Solicitud pendiente de aprobación. Puedes verla en Mis lobbies."
                } else {
                    "Participación confirmada. Puedes verla en Mis lobbies."
                }
            }
        }
    }

    fun salir() {
        seleccion?.cancel()
        ingreso?.cancel()
        identidades.salir()
        mensaje.value = null
    }

    companion object {
        fun factory(context: Context) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val deps = VamosPuesDependencias.obtener(context)
                return IdentidadPruebaViewModel(deps.identidadesDePrueba, deps.lobbyRepository) as T
            }
        }
    }
}
