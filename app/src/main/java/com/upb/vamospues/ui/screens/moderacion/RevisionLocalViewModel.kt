package com.upb.vamospues.ui.screens.moderacion

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.upb.vamospues.data.VamosPuesDependencias
import com.upb.vamospues.data.lobbies.IdentidadLocal
import com.upb.vamospues.data.lobbies.LobbiesRepository
import com.upb.vamospues.data.lobbies.PublicacionPendiente
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.RolUsuario
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RevisionLocalUiState(val aviso: String, val pendientes: List<PublicacionPendiente> = emptyList())

@OptIn(ExperimentalCoroutinesApi::class)
class RevisionLocalViewModel(
    private val repository: LobbiesRepository,
    identidad: IdentidadLocal,
) : ViewModel() {
    val uiState = identidad.observarUsuarioActual().flatMapLatest { usuario ->
        val puedeRevisar = usuario != null &&
            (usuario.rol == RolUsuario.REVISOR || usuario.rol == RolUsuario.ADMINISTRADOR) &&
            usuario.estado == EstadoCuenta.ACTIVA

        if (!puedeRevisar) {
            flowOf(RevisionLocalUiState("No tienes autorización para revisar lobbies."))
        } else {
            repository.observarPendientesRevision().map { resultado ->
                when (resultado) {
                    is Resultado.Error -> RevisionLocalUiState(resultado.mensaje)
                    is Resultado.Exito -> {
                        val pendientes = resultado.datos
                        RevisionLocalUiState(
                            if (pendientes.isEmpty()) "No hay publicaciones pendientes." else "Publicaciones pendientes",
                            pendientes,
                        )
                    }
                }
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RevisionLocalUiState("Cargando…"))

    private val estadoMensaje = MutableStateFlow<String?>(null)
    val mensaje = estadoMensaje.asStateFlow()
    private val estadoEnvio = MutableStateFlow(false)
    val enviando = estadoEnvio.asStateFlow()
    private var comando: Job? = null

    fun revisar(id: String, aprobar: Boolean) {
        if (comando?.isActive == true) return
        if (id.isBlank() || uiState.value.pendientes.none { it.id == id }) {
            estadoMensaje.value = "La publicación ya no está disponible para revisión."
            return
        }
        estadoMensaje.value = null
        estadoEnvio.value = true
        comando = viewModelScope.launch {
            try {
                estadoMensaje.value = (repository.revisarLobby(id, aprobar) as? Resultado.Error)?.mensaje
            } finally {
                estadoEnvio.value = false
            }
        }
    }

    companion object {
        fun factory(context: Context) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val deps = VamosPuesDependencias.obtener(context)
                return RevisionLocalViewModel(deps.lobbyRepository, deps.sesionRepository) as T
            }
        }
    }
}
