package com.example.vamospues.data

import com.example.vamospues.BuildConfig
import com.example.vamospues.data.lobbies.IdentidadLocal
import com.example.vamospues.util.Resultado

interface SelectorIdentidadPrueba : IdentidadLocal {
    suspend fun seleccionar(numero: Int): Resultado<Unit>

    /** Solicitud explícita para seleccionar y, si el perfil aún no existe, crearlo. */
    suspend fun crearPerfil(numero: Int): Resultado<Unit>

    fun salir()
}

internal const val ID_REVISOR_DE_PRUEBA = "revisor-local-prueba"

internal data class PerfilFicticio(val id: String, val nombre: String)

internal fun perfilFicticio(numero: Int): PerfilFicticio? = when {
    numero in 1..2 -> PerfilFicticio("usuario-local-prueba-$numero", "Perfil de prueba $numero")
    numero == 3 && BuildConfig.DEBUG ->
        PerfilFicticio(ID_REVISOR_DE_PRUEBA, "Revisor local de prueba")
    else -> null
}
