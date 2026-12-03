package com.example.vamospues.data

import com.example.vamospues.data.remote.location.PAIS_GEOAPIFY
import com.example.vamospues.data.remote.location.LIMITE_GEOAPIFY
import java.util.Locale

enum class LocationSearchType(internal val codigo: String) {
    BUSQUEDA("search"),
    AUTOCOMPLETADO("autocomplete"),
}

data class LocationQuery(
    val texto: String,
    val tipo: LocationSearchType = LocationSearchType.BUSQUEDA,
) {
    internal val textoNormalizado = texto.trim().replace(Regex("\\s+"), " ")

    internal val queryKey = "$PAIS_GEOAPIFY:$LIMITE_GEOAPIFY:${tipo.codigo}:" +
        textoNormalizado.lowercase(Locale.ROOT)
}
