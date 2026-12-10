package com.upb.vamospues.data.auth

import com.upb.vamospues.data.lobbies.IdentidadLocal
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

sealed interface EstadoSesion {
    data object Cargando : EstadoSesion
    data object SinSesion : EstadoSesion
    data class VerificacionPendiente(val identidad: UsuarioAutenticado) : EstadoSesion
    data class RequierePerfil(val identidad: UsuarioAutenticado) : EstadoSesion
    data class Activa(val usuario: Usuario) : EstadoSesion {
        init {
            require(usuario.estado == EstadoCuenta.ACTIVA)
        }
    }
    data class Restringida(val estado: EstadoCuenta) : EstadoSesion {
        init {
            require(estado != EstadoCuenta.ACTIVA)
        }
    }
    data class Error(val mensaje: String) : EstadoSesion
}

interface SesionRepository : IdentidadLocal {
    val estadoSesion: StateFlow<EstadoSesion>

    suspend fun completarPerfil(nombre: String): Resultado<Unit>
    suspend fun reintentar(): Resultado<Unit>
    suspend fun cerrarSesion(): Resultado<Unit>

    override fun observarUsuarioActual(): Flow<Usuario?> = estadoSesion
        .map { (it as? EstadoSesion.Activa)?.usuario }
        .distinctUntilChanged()

    override suspend fun obtenerUsuarioActual(): Usuario? =
        (estadoSesion.value as? EstadoSesion.Activa)?.usuario
}
