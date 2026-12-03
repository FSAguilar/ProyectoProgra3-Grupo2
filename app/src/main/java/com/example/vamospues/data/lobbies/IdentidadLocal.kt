package com.example.vamospues.data.lobbies

import com.example.vamospues.model.Usuario
import kotlinx.coroutines.flow.Flow

interface IdentidadLocal {
    fun observarUsuarioActual(): Flow<Usuario?>
    suspend fun obtenerUsuarioActual(): Usuario?
}
