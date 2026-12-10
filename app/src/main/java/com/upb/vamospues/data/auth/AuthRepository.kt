package com.upb.vamospues.data.auth

import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    /** Comparte la misma instancia que obtenerUsuarioActual dentro de una sesión. */
    fun observarSesion(): Flow<UsuarioAutenticado?>
    suspend fun obtenerUsuarioActual(): UsuarioAutenticado?
    suspend fun iniciarSesion(email: String, contrasena: String): Resultado<UsuarioAutenticado>
    suspend fun registrar(email: String, contrasena: String): Resultado<UsuarioAutenticado>
    suspend fun recuperarContrasena(email: String): Resultado<Unit>
    suspend fun comprobarCorreo(identidad: UsuarioAutenticado, recargar: Boolean = false): Resultado<Boolean>
    suspend fun enviarVerificacion(identidad: UsuarioAutenticado): Resultado<Unit>

    suspend fun cerrarSesion(): Resultado<Unit>
}
