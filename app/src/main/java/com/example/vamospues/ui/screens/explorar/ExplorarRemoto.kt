package com.example.vamospues.ui.screens.explorar

import com.example.vamospues.model.Categoria
import com.example.vamospues.model.ResumenLobby
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.util.Resultado
import java.time.LocalDate

/*
 * Adaptador de presentación puro para la ruta remota de Explorar (P-09B.2).
 * Todavía no se usa en ExplorarViewModel porque LobbiesRepository devuelve Lobby; A lo conecta
 * al cambiar observarPublicosActivos() a ResumenLobby (ver docs/api/lecturas-handoff.md).
 */

internal const val TEXTO_UBICACION_NO_DISPONIBLE = "Ubicación no disponible"
internal const val TEXTO_CATEGORIA_NO_DISPONIBLE = "Categoría no disponible"
internal const val TEXTO_NIVEL_NO_DISPONIBLE = "Nivel no disponible"
internal const val MENSAJE_EXPLORAR_DATOS_INCOMPLETOS =
    "VamosPues devolvió lobbies con datos incompletos. Intenta de nuevo más tarde."

/** Explorar muestra solo públicos activos, aunque el servidor ya los filtra. */
internal fun ResumenLobby.esVisibleEnExplorar(): Boolean =
    visibilidad == Visibilidad.PUBLICO && estado is Activo

/**
 * Convierte un resumen en tarjeta. Devuelve null si falta el conteo remoto: los cupos no se
 * estiman ni se muestran como cero. La distancia solo se calcula con coordenadas reales del
 * lobby y un origen autorizado; nunca se usa (0,0) como sustituto.
 */
internal fun ResumenLobby.aExplorarItem(origen: Ubicacion?): ExplorarLobbyItem? {
    val disponibles = cuposDisponibles() ?: return null
    val lat = latitud
    val lon = longitud
    val distanciaMetros = if (origen != null && lat != null && lon != null) {
        origen.calcularDistanciaA(Ubicacion(lat, lon, nombreLugar.orEmpty(), "", ""))
    } else {
        null
    }
    return ExplorarLobbyItem(
        id = id,
        titulo = titulo,
        categoriaNombre = categoria ?: TEXTO_CATEGORIA_NO_DISPONIBLE,
        fechaHora = fechaHora,
        nombreLugar = nombreLugar ?: TEXTO_UBICACION_NO_DISPONIBLE,
        cuposDisponibles = disponibles,
        cupoMaximo = cupoMaximo,
        nivelTexto = nivel?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: TEXTO_NIVEL_NO_DISPONIBLE,
        distanciaMetros = distanciaMetros,
        distanciaTexto = distanciaMetros?.let(::formatearDistancia) ?: TEXTO_DISTANCIA_NO_DISPONIBLE,
    )
}

/**
 * Equivalente remoto de ExplorarViewModel.construirEstado. Conserva los mismos estados
 * (Cargando lo emite el ViewModel; Error, SinResultados y Contenido salen de aquí), el filtro
 * por categoría y el filtro por radio. El radio solo descarta lobbies con distancia conocida.
 */
internal fun construirEstadoExplorarRemoto(
    resultadoLobbies: Resultado<List<ResumenLobby>>,
    resultadoCategorias: Resultado<List<Categoria>>,
    categoria: String?,
    radioKm: Int,
    origen: Ubicacion?,
    hoy: LocalDate,
): ExplorarUiState {
    val categoriasDisponibles = categoriasExplorar(resultadoCategorias)
    val resumenes = when (resultadoLobbies) {
        is Resultado.Error -> return ExplorarUiState.Error(
            mensaje = resultadoLobbies.mensaje,
            categoriaSeleccionada = categoria,
            radioKmSeleccionado = radioKm,
        )
        is Resultado.Exito -> resultadoLobbies.datos
    }

    val candidatos = resumenes
        .filter { it.esVisibleEnExplorar() }
        .filter { coincideCategoriaExplorar(it.categoria, categoria) }
        .distinctBy { it.id }
    val items = candidatos.map { resumen ->
        resumen.aExplorarItem(origen) ?: return ExplorarUiState.Error(
            mensaje = MENSAJE_EXPLORAR_DATOS_INCOMPLETOS,
            categoriaSeleccionada = categoria,
            radioKmSeleccionado = radioKm,
        )
    }.filter { item ->
        item.distanciaMetros == null || item.distanciaMetros <= radioKm * 1000.0
    }

    return if (items.isEmpty()) {
        ExplorarUiState.SinResultados(
            categorias = categoriasDisponibles,
            categoriaSeleccionada = categoria,
            radioKmSeleccionado = radioKm,
            tieneOrigenUbicacion = origen != null,
        )
    } else {
        ExplorarUiState.Contenido(
            lobbies = items,
            categorias = categoriasDisponibles,
            categoriaSeleccionada = categoria,
            radioKmSeleccionado = radioKm,
            tieneOrigenUbicacion = origen != null,
            fechaReferencia = hoy,
        )
    }
}
