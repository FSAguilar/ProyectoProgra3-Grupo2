package com.example.vamospues.data.local.lobby

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entidad permanente de categoría de actividad.
 */
@Entity(tableName = "categorias")
data class CategoriaEntity(
    @PrimaryKey
    val id: String,
    val nombre: String,
    val requiereVerificacionEdad: Boolean,
)
