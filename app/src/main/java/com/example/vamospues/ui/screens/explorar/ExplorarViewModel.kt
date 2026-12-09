package com.example.vamospues.ui.screens.explorar

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.vamospues.data.VamosPuesDependencias
import com.example.vamospues.data.lobbies.LobbiesRepository
import com.example.vamospues.data.mappers.CodigosEstado
import com.example.vamospues.model.Categoria
import com.example.vamospues.model.Lobby
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.util.Resultado
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

enum class ExplorarUiVariant(val etiqueta: String) {
    CONTENIDO("Contenido"),
    SIN_RESULTADOS("Sin resultados"),
    CARGANDO("Cargando"),
    ERROR("Error"),
    PARTICIPANDO("Participando"),
}

data class ExplorarLobbyItem(
    val id: String,
    val titulo: String,
    val categoriaNombre: String,
    val fechaHora: LocalDateTime,
    val nombreLugar: String,
    val cuposDisponibles: Int,
    val cupoMaximo: Int,
    val nivelTexto: String,
    val distanciaMetros: Double? = null,
    val distanciaTexto: String = TEXTO_DISTANCIA_NO_DISPONIBLE,
)

sealed interface ExplorarUiState {
    val categoriaSeleccionada: String?
    val radioKmSeleccionado: Int

    data class Cargando(
        override val categoriaSeleccionada: String? = null,
        override val radioKmSeleccionado: Int = RADIO_DEFECTO_KM,
    ) : ExplorarUiState

    data class Contenido(
        val lobbies: List<ExplorarLobbyItem>,
        val categorias: List<String>,
        override val categoriaSeleccionada: String?,
        override val radioKmSeleccionado: Int,
        val tieneOrigenUbicacion: Boolean,
        val fechaReferencia: LocalDate,
    ) : ExplorarUiState

    data class SinResultados(
        val categorias: List<String>,
        override val categoriaSeleccionada: String?,
        override val radioKmSeleccionado: Int,
        val tieneOrigenUbicacion: Boolean,
    ) : ExplorarUiState

    data class Error(
        val mensaje: String,
        override val categoriaSeleccionada: String? = null,
        override val radioKmSeleccionado: Int = RADIO_DEFECTO_KM,
    ) : ExplorarUiState
}

internal const val RADIO_DEFECTO_KM = 5
internal const val TEXTO_DISTANCIA_NO_DISPONIBLE = "Distancia no disponible"
internal val RADIOS_KM_DISPONIBLES = listOf(2, 5, 10)
internal val CATEGORIAS_EXPLORAR_DEFECTO = listOf("Fútbol", "Vóley", "Cine", "Juegos")

private val formatoHora = DateTimeFormatter.ofPattern("HH:mm")
private val formatoFechaCorta = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.forLanguageTag("es"))

internal fun formatearFechaLobby(fechaHora: LocalDateTime, hoy: LocalDate): String =
    when (fechaHora.toLocalDate()) {
        hoy -> "Hoy, ${fechaHora.format(formatoHora)}"
        hoy.plusDays(1) -> "Mañana, ${fechaHora.format(formatoHora)}"
        else -> fechaHora.format(formatoFechaCorta).replace(".", "")
    }

/** Etiquetas de chips de categoría; compartido por la ruta local y la remota. */
internal fun categoriasExplorar(resultadoCategorias: Resultado<List<Categoria>>): List<String> =
    when (resultadoCategorias) {
        is Resultado.Exito -> resultadoCategorias.datos
            .map { if (it.nombre.equals("Juegos de mesa", ignoreCase = true)) "Juegos" else it.nombre }
            .ifEmpty { CATEGORIAS_EXPLORAR_DEFECTO }
        is Resultado.Error -> CATEGORIAS_EXPLORAR_DEFECTO
    }

internal fun coincideCategoriaExplorar(nombreCategoria: String?, filtro: String?): Boolean {
    if (filtro == null) return true
    if (nombreCategoria == null) return false
    return nombreCategoria.equals(filtro, ignoreCase = true) ||
        (filtro == "Juegos" && nombreCategoria.equals("Juegos de mesa", ignoreCase = true))
}

internal fun formatearDistancia(metros: Double): String {
    if (metros < 1000.0) {
        return "${metros.roundToInt()} m"
    }
    val km = metros / 1000.0
    return String.format(Locale.forLanguageTag("es"), "%.1f km", km)
}

@OptIn(ExperimentalCoroutinesApi::class)
class ExplorarViewModel(
    private val repository: LobbiesRepository,
    private val clock: Clock = Clock.system(ZoneId.of(CodigosEstado.ZONA_BOLIVIA)),
) : ViewModel() {

    private val categoriaSeleccionada = MutableStateFlow<String?>(null)
    private val radioKmSeleccionado = MutableStateFlow(RADIO_DEFECTO_KM)
    private val origenManual = MutableStateFlow<Ubicacion?>(null)
    private val recargaTrigger = MutableStateFlow(0)

    val uiState: StateFlow<ExplorarUiState> = recargaTrigger
        .flatMapLatest {
            combine(
                repository.observarPublicosActivos(),
                repository.observarCategorias(),
                categoriaSeleccionada,
                radioKmSeleccionado,
                origenManual,
            ) { resultadoLobbies, resultadoCategorias, categoria, radioKm, origen ->
                construirEstado(
                    resultadoLobbies = resultadoLobbies,
                    resultadoCategorias = resultadoCategorias,
                    categoria = categoria,
                    radioKm = radioKm,
                    origen = origen,
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ExplorarUiState.Cargando(),
        )

    fun alternarCategoria(etiqueta: String) {
        categoriaSeleccionada.value = if (categoriaSeleccionada.value == etiqueta) null else etiqueta
    }

    fun seleccionarRadioKm(radioKm: Int) {
        if (radioKm in RADIOS_KM_DISPONIBLES) {
            radioKmSeleccionado.value = radioKm
        }
    }

    fun establecerOrigenManual(ubicacion: Ubicacion?) {
        origenManual.value = ubicacion
    }

    fun reintentar() {
        recargaTrigger.value += 1
    }

    private fun construirEstado(
        resultadoLobbies: Resultado<List<Lobby>>,
        resultadoCategorias: Resultado<List<Categoria>>,
        categoria: String?,
        radioKm: Int,
        origen: Ubicacion?,
    ): ExplorarUiState {
        val categoriasDisponibles = categoriasExplorar(resultadoCategorias)

        return when (resultadoLobbies) {
            is Resultado.Error -> ExplorarUiState.Error(
                mensaje = resultadoLobbies.mensaje,
                categoriaSeleccionada = categoria,
                radioKmSeleccionado = radioKm,
            )
            is Resultado.Exito -> {
                val hoy = LocalDate.now(clock)
                val filtrados = resultadoLobbies.datos
                    .asSequence()
                    .filter { it.esPublico() && it.estadoActual is Activo }
                    .filter { lobby -> coincideCategoriaExplorar(lobby.categoria.nombre, categoria) }
                    .map { lobby ->
                        val distanciaMetros = origen?.calcularDistanciaA(lobby.ubicacion)
                        val distanciaTexto = if (distanciaMetros != null) {
                            formatearDistancia(distanciaMetros)
                        } else {
                            TEXTO_DISTANCIA_NO_DISPONIBLE
                        }
                        ExplorarLobbyItem(
                            id = lobby.id,
                            titulo = lobby.titulo,
                            categoriaNombre = lobby.categoria.nombre,
                            fechaHora = lobby.fechaHora,
                            nombreLugar = lobby.ubicacion.nombreLugar,
                            cuposDisponibles = lobby.cuposDisponibles(),
                            cupoMaximo = lobby.cupoMaximo,
                            nivelTexto = lobby.nivel.name.lowercase().replaceFirstChar { it.uppercase() },
                            distanciaMetros = distanciaMetros,
                            distanciaTexto = distanciaTexto,
                        )
                    }
                    .filter { item ->
                        // Solo aplica filtro de radio si existe origen autorizado; si es null no filtra.
                        item.distanciaMetros == null || item.distanciaMetros <= radioKm * 1000.0
                    }
                    .toList()

                if (filtrados.isEmpty()) {
                    ExplorarUiState.SinResultados(
                        categorias = categoriasDisponibles,
                        categoriaSeleccionada = categoria,
                        radioKmSeleccionado = radioKm,
                        tieneOrigenUbicacion = origen != null,
                    )
                } else {
                    ExplorarUiState.Contenido(
                        lobbies = filtrados,
                        categorias = categoriasDisponibles,
                        categoriaSeleccionada = categoria,
                        radioKmSeleccionado = radioKm,
                        tieneOrigenUbicacion = origen != null,
                        fechaReferencia = hoy,
                    )
                }
            }
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val dependencias = VamosPuesDependencias.obtener(context)
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return ExplorarViewModel(dependencias.lobbyRepository) as T
                }
            }
        }
    }
}
