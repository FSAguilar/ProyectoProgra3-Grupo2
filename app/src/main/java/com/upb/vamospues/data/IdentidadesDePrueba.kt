package com.upb.vamospues.data

import android.database.sqlite.SQLiteException
import com.upb.vamospues.data.local.VamosPuesDatabase
import com.upb.vamospues.data.local.lobby.IdentidadLocalDao
import com.upb.vamospues.data.local.lobby.UsuarioEntity
import com.upb.vamospues.data.mappers.aCodigo
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

class IdentidadesDePrueba(
    private val database: VamosPuesDatabase,
    private val identidad: IdentidadLocalDao,
) : SelectorIdentidadPrueba {
    override fun observarUsuarioActual() = identidad.observarUsuarioActual()

    override suspend fun obtenerUsuarioActual() = identidad.obtenerUsuarioActual()

    override suspend fun seleccionar(numero: Int): Resultado<Unit> {
        val perfil = perfilFicticio(numero) ?: return Resultado.Error("Perfil de prueba no disponible.")
        salir()
        return try {
            database.usuarioDao().insertarSiNoExiste(
                UsuarioEntity(perfil.id, perfil.nombre, "", 0, EstadoCuenta.ACTIVA.aCodigo()),
            )
            currentCoroutineContext().ensureActive()
            identidad.seleccionarUsuario(perfil.id)
            Resultado.Exito(Unit)
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudo seleccionar el perfil local.")
        }
    }

    override suspend fun crearPerfil(numero: Int) = seleccionar(numero)

    override fun salir() = identidad.seleccionarUsuario(null)

    companion object {
        const val ID_REVISOR = ID_REVISOR_DE_PRUEBA
    }
}
