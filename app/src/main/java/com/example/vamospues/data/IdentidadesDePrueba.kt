package com.example.vamospues.data

import android.database.sqlite.SQLiteException
import com.example.vamospues.data.local.VamosPuesDatabase
import com.example.vamospues.data.local.lobby.IdentidadLocalDao
import com.example.vamospues.data.local.lobby.UsuarioEntity
import com.example.vamospues.data.mappers.aCodigo
import com.example.vamospues.model.enums.EstadoCuenta
import com.example.vamospues.util.Resultado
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
        const val ID_REVISOR = "revisor-local-prueba"
    }
}
