package com.example.vamospues.ui.screens.perfil

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.vamospues.data.SelectorIdentidadPrueba
import com.example.vamospues.data.VamosPuesDependencias
import com.example.vamospues.data.lobbies.LobbiesRepository
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class IdentidadPruebaViewModel(
    private val identidades: SelectorIdentidadPrueba,
    private val lobbies: LobbiesRepository,
) : ViewModel() {
    val usuario = identidades.observarUsuarioActual()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    private val recargaPerfil = MutableStateFlow(0)
    val perfil = usuario.flatMapLatest { actual ->
        if (actual == null) {
            flowOf(null)
        } else {
            recargaPerfil.flatMapLatest {
                lobbies.observarMisLobbies().map { resultado ->
                    when (resultado) {
                        is Resultado.Error -> PerfilUiState.Error
                        is Resultado.Exito -> PerfilUiState.Contenido(actual, resultado.datos.filter { lobby ->
                            lobby.usuarioIdConsulta == actual.id &&
                                (lobby.esOrganizador == true || lobby.estadoParticipacion != null)
                        })
                    }
                }.onStart { emit(PerfilUiState.Cargando) }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(replayExpirationMillis = 0), null)

    fun reintentarPerfil() {
        recargaPerfil.value += 1
    }

    private val mensaje = MutableStateFlow<String?>(null)
    val error = mensaje.asStateFlow()
    private var seleccion: Job? = null

    fun seleccionar(numero: Int) = cambiarPerfil { identidades.seleccionar(numero) }

    fun crearPerfil(numero: Int) = cambiarPerfil { identidades.crearPerfil(numero) }

    private fun cambiarPerfil(accion: suspend () -> Resultado<Unit>) {
        seleccion?.cancel()
        ingreso?.cancel()
        mensaje.value = null
        seleccion = viewModelScope.launch {
            val resultado = accion()
            ensureActive()
            mensaje.value = (resultado as? Resultado.Error)?.mensaje
        }
    }

    private var ingreso: Job? = null

    fun usarInvitacion(lobbyId: String, codigo: String) {
        if (seleccion?.isActive == true || ingreso?.isActive == true || usuario.value == null) return
        ingreso = viewModelScope.launch {
            val resultado = lobbies.participar(lobbyId, codigo)
            ensureActive()
            mensaje.value = when (resultado) {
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
