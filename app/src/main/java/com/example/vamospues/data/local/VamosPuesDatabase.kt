package com.example.vamospues.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.vamospues.data.local.lobby.CategoriaDao
import com.example.vamospues.data.local.lobby.CategoriaEntity
import com.example.vamospues.data.local.lobby.LobbyDao
import com.example.vamospues.data.local.lobby.LobbyEntity
import com.example.vamospues.data.local.lobby.ParticipacionDao
import com.example.vamospues.data.local.lobby.ParticipacionEntity
import com.example.vamospues.data.local.lobby.UsuarioDao
import com.example.vamospues.data.local.lobby.UsuarioEntity

/**
 * Base de datos permanente de dominio de VamosPues (`vamospues.db`).
 *
 * Independiente de cualquier caché remota reconstruible.
 */
@Database(
    entities = [
        UsuarioEntity::class,
        CategoriaEntity::class,
        LobbyEntity::class,
        ParticipacionEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class VamosPuesDatabase : RoomDatabase() {
    abstract fun usuarioDao(): UsuarioDao
    abstract fun categoriaDao(): CategoriaDao
    abstract fun lobbyDao(): LobbyDao
    abstract fun participacionDao(): ParticipacionDao

    companion object {
        const val NOMBRE_BASE = "vamospues.db"

        @Volatile
        private var instancia: VamosPuesDatabase? = null

        fun obtenerInstancia(context: Context): VamosPuesDatabase {
            return instancia ?: synchronized(this) {
                instancia ?: Room.databaseBuilder(
                    context.applicationContext,
                    VamosPuesDatabase::class.java,
                    NOMBRE_BASE,
                ).build().also { instancia = it }
            }
        }
    }
}
