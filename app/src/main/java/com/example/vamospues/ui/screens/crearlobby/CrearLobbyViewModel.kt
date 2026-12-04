package com.example.vamospues.ui.screens.crearlobby

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.vamospues.data.VamosPuesDependencias
import com.example.vamospues.data.lobbies.LobbiesRepository
import com.example.vamospues.data.lobbies.SolicitudCrearLobby
import com.example.vamospues.data.mappers.CodigosEstado
import com.example.vamospues.model.Categoria
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.model.estado.EstadoLobby
import com.example.vamospues.util.Resultado
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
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

data class BorradorCrearLobby(
    val titulo: String = "",
    val descripcion: String = "",
    val categoriaSeleccionada: String = "",
    val fechaDia: Long? = null,
    val horaMinuto: Int? = null,
    val cupos: Int = 10,
    val esPrivado: Boolean = false,
    val requiereAprobacion: Boolean = true,
    val nombreLugar: String = "",
    val direccion: String = "",
    val referencia: String = "",
)

data class CrearLobbyUiState(
    val borrador: BorradorCrearLobby = BorradorCrearLobby(),
    val categorias: List<Categoria> = emptyList(),
    val estaPublicando: Boolean = false,
    val erroresCampos: Map<CampoCrearLobby, String> = emptyMap(),
    val errorGeneral: String? = null,
    val lobbyCreadoId: String? = null,
)

private data class EstadoLocalCreacion(
    val borrador: BorradorCrearLobby = BorradorCrearLobby(),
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
            borrador = local.borrador,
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
        publicar(SolicitudCrearLobby(titulo, descripcion, fechaHora, zona, cupoMaximo, tipoAcceso, visibilidad, categoriaId,
            Ubicacion(latitud, longitud, nombreLugar, direccion, referencia), nivel))
    }

    fun editar(cambio: (BorradorCrearLobby) -> BorradorCrearLobby) {
        estadoLocal.update { it.copy(borrador = cambio(it.borrador), errorGeneral = null) }
    }

    fun publicarBorrador(ubicacion: Ubicacion?) {
        val borrador = estadoLocal.value.borrador
        val fecha = borrador.fechaDia?.let(LocalDate::ofEpochDay)
        val hora = borrador.horaMinuto?.let { LocalTime.of(it / 60, it % 60) }
        if (fecha == null || hora == null) {
            estadoLocal.update { it.copy(errorGeneral = "Selecciona la fecha y hora del encuentro.") }
            return
        }
        if (ubicacion == null) {
            estadoLocal.update { it.copy(errorGeneral = "Selecciona o confirma la ubicación.") }
            return
        }
        publicar(
            SolicitudCrearLobby(
                titulo = borrador.titulo.trim(),
                descripcion = borrador.descripcion.trim(),
                fechaHora = LocalDateTime.of(fecha, hora),
                cupoMaximo = borrador.cupos,
                tipoAcceso = if (borrador.requiereAprobacion) TipoAcceso.CON_APROBACION else TipoAcceso.AUTOMATICO,
                visibilidad = if (borrador.esPrivado) Visibilidad.PRIVADO else Visibilidad.PUBLICO,
                categoriaId = borrador.categoriaSeleccionada,
                ubicacion = Ubicacion(ubicacion.latitud, ubicacion.longitud, ubicacion.nombreLugar,
                    ubicacion.direccion, borrador.referencia.trim()),
                nivel = NivelHabilidad.PRINCIPIANTE,
            ),
        )
    }

    fun publicar(solicitud: SolicitudCrearLobby) {
        if (estadoLocal.value.estaPublicando || estadoLocal.value.lobbyCreadoId != null) return

        val errores = validarCampos(
            categoriaId = solicitud.categoriaId,
            titulo = solicitud.titulo,
            descripcion = solicitud.descripcion,
            fechaHora = solicitud.fechaHora,
            cupoMaximo = solicitud.cupoMaximo,
            nombreLugar = solicitud.ubicacion.nombreLugar,
            latitud = solicitud.ubicacion.latitud,
            longitud = solicitud.ubicacion.longitud,
            zona = solicitud.zona,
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
        return repository.revisarLobby(lobbyId, aprobar)
    }

    suspend fun actualizarLobby(lobbyId: String, solicitud: SolicitudCrearLobby): Resultado<Unit> {
        return repository.actualizarLobby(lobbyId, solicitud)
    }

    suspend fun eliminarLobby(lobbyId: String): Resultado<Unit> {
        return repository.eliminarLobby(lobbyId)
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
