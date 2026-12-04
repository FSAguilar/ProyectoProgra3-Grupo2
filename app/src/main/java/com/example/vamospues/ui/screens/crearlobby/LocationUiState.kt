package com.example.vamospues.ui.screens.crearlobby

import com.example.vamospues.model.LocationAttribution
import com.example.vamospues.model.LocationSearchResult
import com.example.vamospues.model.Ubicacion

internal const val MINIMO_BUSQUEDA = 3

data class LocationUiState(
    val texto: String = "",
    val resultados: List<LocationSearchResult> = emptyList(),
    val cargando: Boolean = false,
    val consultaCompletada: Boolean = false,
    val errorLocal: String? = null,
    val avisoRemoto: String? = null,
    val seleccionada: Ubicacion? = null,
    val datosLocales: Boolean = false,
    val desactualizados: Boolean = false,
    val atribucionSeleccionada: LocationAttribution? = null,
    val mapa: ByteArray? = null,
)
