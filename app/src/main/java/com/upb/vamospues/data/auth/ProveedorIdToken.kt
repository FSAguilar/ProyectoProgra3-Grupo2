package com.upb.vamospues.data.auth

import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado

fun interface ProveedorIdToken {
    /** Falla si la sesión ya no corresponde a la identidad solicitada. */
    suspend fun obtenerIdToken(identidad: UsuarioAutenticado): Resultado<String>
}
