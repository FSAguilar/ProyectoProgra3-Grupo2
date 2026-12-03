package com.example.vamospues.ui.screens.crearlobby

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.vamospues.data.LobbyRepository
import com.example.vamospues.data.VamosPuesDependencias
import com.example.vamospues.data.lobbies.LobbiesRepository
import com.example.vamospues.data.lobbies.SolicitudCrearLobby
import com.example.vamospues.data.local.lobby.CodigosEstado
import com.example.vamospues.model.Categoria
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.model.estado.EstadoLobby
import com.example.vamospues.util.Resultado
import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class CampoCrearLobby {
    TITULO,
    DESCRIPCION,
    CATEGORIA,
    FECHA_HORA,
    CUPO,
    LUGAR,
    COORDENADAS,
}

data class CrearLobbyUiState(
    val categorias: List<Categoria> = emptyList(),
    val estaPublicando: Boolean = false,
    val erroresCampos: Map<CampoCrearLobby, String> = emptyMap(),
    val errorGeneral: String? = null,
    val lobbyCreadoId: String? = null,
)

private data class EstadoLocalCreacion(
    val estaPublicando: Boolean = false,
    val erroresCampos: Map<CampoCrearLobby, String> = emptyMap(),
    val errorGeneral: String? = null,
    val lobbyCreadoId: String? = null,
)

class CrearLobbyViewModel(
    private val repository: LobbiesRepository,
    private val clock: Clock = Clock.system(ZoneId.of(CodigosEstado.ZONA_BOLIVIA)),
) : ViewModel() {

    private val estadoLocal = MutableStateFlow(EstadoLocalCreacion())

    val uiState: StateFlow<CrearLobbyUiState> = combine(
        repository.observarCategorias(),
        estadoLocal,
    ) { resultadoCategorias, local ->
        val categorias = when (resultadoCategorias) {
            is Resultado.Exito -> resultadoCategorias.datos
            is Resultado.Error -> emptyList()
        }
        val errorCategorias = if (resultadoCategorias is Resultado.Error && local.errorGeneral == null) {
            resultadoCategorias.mensaje
        } else {
            local.errorGeneral
        }
        CrearLobbyUiState(
            categorias = categorias,
            estaPublicando = local.estaPublicando,
            erroresCampos = local.erroresCampos,
            errorGeneral = errorCategorias,
            lobbyCreadoId = local.lobbyCreadoId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CrearLobbyUiState(),
    )

    fun crearLobby(
        categoriaId: String,
        titulo: String,
        descripcion: String,
        fechaHora: LocalDateTime,
        cupoMaximo: Int,
        nivel: NivelHabilidad,
        tipoAcceso: TipoAcceso,
        visibilidad: Visibilidad,
        nombreLugar: String,
        direccion: String,
        referencia: String,
        latitud: Double,
        longitud: Double,
        zona: ZoneId = ZoneId.of(CodigosEstado.ZONA_BOLIVIA),
    ) {
        if (estadoLocal.value.estaPublicando) return

        val errores = validarCampos(
            categoriaId = categoriaId,
            titulo = titulo,
            descripcion = descripcion,
            fechaHora = fechaHora,
            cupoMaximo = cupoMaximo,
            nombreLugar = nombreLugar,
            latitud = latitud,
            longitud = longitud,
            zona = zona,
        )
        if (errores.isNotEmpty()) {
            estadoLocal.update {
                it.copy(
                    erroresCampos = errores,
                    errorGeneral = "Revisa los campos marcados antes de publicar.",
                )
            }
            return
        }

        val solicitud = SolicitudCrearLobby(
            titulo = titulo.trim(),
            descripcion = descripcion.trim(),
            fechaHora = fechaHora,
            zona = zona,
            cupoMaximo = cupoMaximo,
            tipoAcceso = tipoAcceso,
            visibilidad = visibilidad,
            categoriaId = categoriaId.trim(),
            ubicacion = Ubicacion(
                latitud = latitud,
                longitud = longitud,
                nombreLugar = nombreLugar.trim(),
                direccion = direccion.trim(),
                referencia = referencia.trim(),
            ),
            nivel = nivel,
        )

        estadoLocal.update {
            it.copy(
                estaPublicando = true,
                erroresCampos = emptyMap(),
                errorGeneral = null,
                lobbyCreadoId = null,
            )
        }

        viewModelScope.launch {
            when (val resultado = repository.crearLobby(solicitud)) {
                is Resultado.Exito -> estadoLocal.update {
                    it.copy(
                        estaPublicando = false,
                        lobbyCreadoId = resultado.datos,
                    )
                }
                is Resultado.Error -> estadoLocal.update {
                    it.copy(
                        estaPublicando = false,
                        errorGeneral = resultado.mensaje,
                    )
                }
            }
        }
    }

    suspend fun revisarLobbyAutorizado(lobbyId: String, aprobar: Boolean): Resultado<EstadoLobby> {
        val repo = repository as? LobbyRepository
            ?: return Resultado.Error("La revisión local requiere LobbyRepository.")
        return repo.revisarLobby(lobbyId, aprobar)
    }

    suspend fun actualizarLobby(lobbyId: String, solicitud: SolicitudCrearLobby): Resultado<Unit> {
        val repo = repository as? LobbyRepository
            ?: return Resultado.Error("La actualización requiere LobbyRepository.")
        return repo.actualizarLobby(lobbyId, solicitud)
    }

    suspend fun eliminarLobby(lobbyId: String): Resultado<Unit> {
        val repo = repository as? LobbyRepository
            ?: return Resultado.Error("La eliminación requiere LobbyRepository.")
        return repo.eliminarLobby(lobbyId)
    }

    fun consumirLobbyCreado() {
        estadoLocal.update { it.copy(lobbyCreadoId = null) }
    }

    fun limpiarError() {
        estadoLocal.update { it.copy(errorGeneral = null) }
    }

    private fun validarCampos(
        categoriaId: String,
        titulo: String,
        descripcion: String,
        fechaHora: LocalDateTime,
        cupoMaximo: Int,
        nombreLugar: String,
        latitud: Double,
        longitud: Double,
        zona: ZoneId,
    ): Map<CampoCrearLobby, String> {
        val errores = mutableMapOf<CampoCrearLobby, String>()
        if (titulo.isBlank()) errores[CampoCrearLobby.TITULO] = "Ingresa un título para el lobby."
        if (descripcion.isBlank()) errores[CampoCrearLobby.DESCRIPCION] = "Agrega una descripción."
        if (categoriaId.isBlank()) errores[CampoCrearLobby.CATEGORIA] = "Selecciona una categoría."
        if (cupoMaximo <= 0) errores[CampoCrearLobby.CUPO] = "El cupo debe ser mayor a cero."
        if (nombreLugar.isBlank()) errores[CampoCrearLobby.LUGAR] = "Indica el lugar del encuentro."
        if (!latitud.isFinite() || latitud !in -90.0..90.0 || !longitud.isFinite() || longitud !in -180.0..180.0) {
            errores[CampoCrearLobby.COORDENADAS] = "Coordenadas geográficas inválidas."
        }
        val ahoraEnZona = LocalDateTime.now(clock.withZone(zona))
        if (fechaHora.isBefore(ahoraEnZona)) {
            errores[CampoCrearLobby.FECHA_HORA] = "La fecha y hora deben ser futuras."
        }
        return errores
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val dependencias = VamosPuesDependencias.obtener(context)
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return CrearLobbyViewModel(dependencias.lobbyRepository) as T
                }
            }
        }
    }
}
