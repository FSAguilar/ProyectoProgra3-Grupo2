package com.upb.vamospues.data.auth

import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado

fun interface ProveedorIdToken {
    /** Usa la identidad que entregó AuthRepository para la sesión vigente. */
    suspend fun obtenerIdToken(identidad: UsuarioAutenticado): Resultado<String>
}
