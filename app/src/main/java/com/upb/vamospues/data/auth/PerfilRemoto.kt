package com.upb.vamospues.data.auth

import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.RolUsuario
import com.upb.vamospues.util.Resultado

data class PerfilPrivado(
    val id: String,
    val nombre: String,
    val email: String,
    val reputacionKarma: Int,
    val estado: EstadoCuenta,
    val rol: RolUsuario,
) {
    fun aUsuario(): Usuario = Usuario(
        id = id,
        nombre = nombre,
        email = email,
        reputacionKarma = reputacionKarma,
        estado = estado,
        rol = rol,
    )
}

interface PerfilRemoto {
    /** Exito(null) se reserva para una respuesta inequívoca de perfil inexistente. */
    suspend fun obtenerMiPerfil(identidad: UsuarioAutenticado): Resultado<PerfilPrivado?>

    suspend fun crearMiPerfil(
        identidad: UsuarioAutenticado,
        nombre: String,
    ): Resultado<PerfilPrivado>

    suspend fun actualizarMiPerfil(
        identidad: UsuarioAutenticado,
        nombre: String,
    ): Resultado<PerfilPrivado>
}
