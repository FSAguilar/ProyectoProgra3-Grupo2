package com.upb.vamospues.data.lobbies

import com.upb.vamospues.model.Usuario
import kotlinx.coroutines.flow.Flow

interface IdentidadLocal {
    fun observarUsuarioActual(): Flow<Usuario?>
    suspend fun obtenerUsuarioActual(): Usuario?
}
