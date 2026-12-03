package com.example.vamospues.data.local.lobby

import com.example.vamospues.data.lobbies.IdentidadLocal
import com.example.vamospues.model.Usuario
import com.example.vamospues.data.mappers.aDominio
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Identidad local de prueba: guarda únicamente el ID seleccionado y resuelve la entidad
 * correspondiente desde `usuarios` en Room; emite `null` cuando no hay selección o falta en BD.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class IdentidadLocalDao(
    private val usuarioDao: UsuarioDao,
    usuarioInicialId: String? = null,
) : IdentidadLocal {
    private val usuarioIdSeleccionado = MutableStateFlow(usuarioInicialId)

    fun seleccionarUsuario(usuarioId: String?) {
        usuarioIdSeleccionado.value = usuarioId
    }

    override fun observarUsuarioActual(): Flow<Usuario?> =
        usuarioIdSeleccionado.flatMapLatest { id ->
            if (id.isNullOrBlank()) {
                flowOf(null)
            } else {
                usuarioDao.observarPorId(id).map { entity -> entity?.aDominio() }
            }
        }

    override suspend fun obtenerUsuarioActual(): Usuario? {
        val id = usuarioIdSeleccionado.value ?: return null
        if (id.isBlank()) return null
        return usuarioDao.obtenerPorId(id)?.aDominio()
    }
}
