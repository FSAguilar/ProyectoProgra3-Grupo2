package com.example.vamospues.ui.screens.mislobbies

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.vamospues.data.VamosPuesDependencias
import com.example.vamospues.data.lobbies.IdentidadLocal
import com.example.vamospues.data.lobbies.LobbiesRepository
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
class MisLobbiesViewModel(
    private val repository: LobbiesRepository,
    private val identidadLocal: IdentidadLocal,
) : ViewModel() {

    private val _tab = MutableStateFlow(MisLobbiesTab.CREADOS)
    val tab: StateFlow<MisLobbiesTab> = _tab.asStateFlow()

    private val recargaTrigger = MutableStateFlow(0)

    val usuarioActualId: StateFlow<String?> = identidadLocal.observarUsuarioActual()
        .map { it?.id }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(replayExpirationMillis = 0),
            initialValue = null,
        )

    val uiState: StateFlow<MisLobbiesUiState> = identidadLocal.observarUsuarioActual()
        .flatMapLatest { usuario ->
            if (usuario == null) {
                flowOf(MisLobbiesUiState.Contenido(emptyList(), emptyList()))
            } else {
                recargaTrigger.flatMapLatest {
                    repository.observarMisLobbies().map { resultado ->
                        when (resultado) {
                            is Resultado.Error -> MisLobbiesUiState.Error
                            is Resultado.Exito -> misLobbiesDesdeResumenes(
                                usuario.id,
                                resultado.datos.filter { it.usuarioIdConsulta == usuario.id },
                            )
                        }
                    }.onStart { emit(MisLobbiesUiState.Cargando) }
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(replayExpirationMillis = 0),
            initialValue = MisLobbiesUiState.Cargando,
        )

    fun seleccionarTab(tab: MisLobbiesTab) {
        _tab.value = tab
    }

    fun reintentar() {
        recargaTrigger.value += 1
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val dependencias = VamosPuesDependencias.obtener(context)
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MisLobbiesViewModel(
                        repository = dependencias.lobbyRepository,
                        identidadLocal = dependencias.identidadLocal,
                    ) as T
                }
            }
        }
    }
}
