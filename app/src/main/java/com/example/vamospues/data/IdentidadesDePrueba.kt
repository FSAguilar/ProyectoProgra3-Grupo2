package com.example.vamospues.data

import android.database.sqlite.SQLiteException
import com.example.vamospues.BuildConfig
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
) {
    fun observarUsuarioActual() = identidad.observarUsuarioActual()

    suspend fun seleccionar(numero: Int): Resultado<Unit> {
        require(numero in 1..2 || numero == 3 && BuildConfig.DEBUG)
        val id = if (numero == 3) ID_REVISOR else "usuario-local-prueba-$numero"
        return try {
            database.usuarioDao().insertarSiNoExiste(
                UsuarioEntity(id, if (numero == 3) "Revisor local de prueba" else "Perfil de prueba $numero", "", 0, EstadoCuenta.ACTIVA.aCodigo()),
            )
            currentCoroutineContext().ensureActive()
            identidad.seleccionarUsuario(id)
            Resultado.Exito(Unit)
        } catch (_: SQLiteException) {
            Resultado.Error("No se pudo seleccionar el perfil local.")
        }
    }

    fun salir() = identidad.seleccionarUsuario(null)

    companion object {
        const val ID_REVISOR = "revisor-local-prueba"
    }
}
