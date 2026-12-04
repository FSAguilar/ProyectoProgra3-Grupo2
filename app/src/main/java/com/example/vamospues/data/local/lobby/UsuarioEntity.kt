package com.example.vamospues.data.local.lobby

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Entidad permanente de usuario.
 *
 * No almacena contraseñas ni tokens. [estado] guarda el código estable de `EstadoCuenta`.
 */
@Entity(tableName = "usuarios")
data class UsuarioEntity(
    @PrimaryKey
    val id: String,
    val nombre: String,
    val email: String,
    val reputacionKarma: Int,
    val estado: String,
)
