package com.upb.vamospues.ui.screens.perfil

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.upb.vamospues.data.VamosPuesDependencias
import com.upb.vamospues.data.lobbies.IdentidadLocal
import com.upb.vamospues.data.lobbies.LobbiesRepository
import com.upb.vamospues.model.ResumenLobby
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.enums.EstadoParticipacion
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Perfil de la cuenta autenticada: datos del perfil privado validado, historial propio e
 * invitaciones. Todo se deriva de [IdentidadLocal] (la sesión), nunca de un selector de pruebas.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PerfilViewModel(
    identidad: IdentidadLocal,
    private val lobbies: LobbiesRepository,
) : ViewModel() {

    val usuario: StateFlow<Usuario?> = identidad.observarUsuarioActual()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val recarga = MutableStateFlow(0)

    /** Sin identidad o mientras cambia de cuenta se muestra Cargando: nunca el historial de otra cuenta. */
    val perfil: StateFlow<PerfilUiState> = usuario.flatMapLatest { actual ->
        if (actual == null) {
            flowOf(PerfilUiState.Cargando)
        } else {
            recarga.flatMapLatest {
                lobbies.observarMisLobbies().map { resultado ->
                    when (resultado) {
                        is Resultado.Error -> PerfilUiState.Error
                        is Resultado.Exito -> PerfilUiState.Contenido(actual, historialDe(actual, resultado.datos))
                    }
                }.onStart { emit(PerfilUiState.Cargando) }
            }
        }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000, replayExpirationMillis = 0),
        PerfilUiState.Cargando,
    )

    private val _mensaje = MutableStateFlow<String?>(null)
    val mensaje: StateFlow<String?> = _mensaje.asStateFlow()

    private val _invitacionEnCurso = MutableStateFlow(false)
    val invitacionEnCurso: StateFlow<Boolean> = _invitacionEnCurso.asStateFlow()

    private var ingreso: Job? = null
    private var usuarioIdVisto: String? = null

    init {
        // Al cambiar de cuenta se descarta cualquier invitación en curso y su mensaje.
        viewModelScope.launch {
            usuario.collect { actual ->
                if (actual?.id != usuarioIdVisto) {
                    usuarioIdVisto = actual?.id
                    ingreso?.cancel()
                    _invitacionEnCurso.value = false
                    _mensaje.value = null
                }
            }
        }
    }

    fun reintentar() {
        recarga.value += 1
    }

    fun usarInvitacion(lobbyId: String, codigo: String) {
        val actual = usuario.value ?: return
        if (lobbyId.isBlank() || codigo.isBlank() || ingreso?.isActive == true) return
        _mensaje.value = null
        _invitacionEnCurso.value = true
        ingreso = viewModelScope.launch {
            val resultado = lobbies.participar(lobbyId.trim(), codigo.trim())
            ensureActive()
            _invitacionEnCurso.value = false
            if (usuario.value?.id != actual.id) return@launch
            _mensaje.value = when (resultado) {
                is Resultado.Error -> resultado.mensaje
                is Resultado.Exito -> if (resultado.datos == EstadoParticipacion.PENDIENTE) {
                    "Solicitud pendiente de aprobación. Puedes verla en Mis lobbies."
                } else {
                    "Participación confirmada. Puedes verla en Mis lobbies."
                }
            }
            if (resultado is Resultado.Exito) reintentar()
        }
    }

    fun descartarMensaje() {
        _mensaje.value = null
    }

    companion object {
        fun factory(context: Context) = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val deps = VamosPuesDependencias.obtener(context)
                return PerfilViewModel(deps.identidadLocal, deps.lobbyRepository) as T
            }
        }
    }
}

/** Solo lobbies consultados para esta cuenta en los que organiza o participa. */
internal fun historialDe(usuario: Usuario, lobbies: List<ResumenLobby>) =
    lobbies.filter { lobby ->
        lobby.usuarioIdConsulta == usuario.id &&
            (lobby.esOrganizador == true || lobby.estadoParticipacion != null)
    }
