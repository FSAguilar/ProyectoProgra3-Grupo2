package com.example.vamospues.data

import android.content.Context
import com.example.vamospues.data.local.calendar.CalendarDatabase
import com.example.vamospues.data.local.lobby.IdentidadLocalDao
import com.example.vamospues.data.local.VamosPuesDatabase
import com.example.vamospues.data.remote.calendar.CalendarRemoteDataSource
import com.example.vamospues.data.remote.qr.QrRemoteDataSource
import java.io.File

/**
 * Contenedor de dependencias de datos para los ViewModels de la aplicación.
 *
 * Mantiene una única instancia de [VamosPuesDatabase], [LobbyRepository] y [QrRepository]
 * sobre `applicationContext`, sin usar `FakeData` como respaldo en modo normal.
 */
class VamosPuesDependencias private constructor(appContext: Context) {
    val database: VamosPuesDatabase = VamosPuesDatabase.obtenerInstancia(appContext)
    val identidadLocal: IdentidadLocalDao = IdentidadLocalDao(database.usuarioDao())
    val lobbyRepository: LobbyRepository = LobbyRepository(
        database = database,
        identidadLocal = identidadLocal,
    )
    val qrRepository: QrRepository = QrRepository(
        remoteDataSource = QrRemoteDataSource.crear(),
        cacheDir = File(appContext.cacheDir, "qr_demo"),
    )

    val calendarRepository: CalendarRepository by lazy {
        CalendarRepository(
            dao = CalendarDatabase.getInstance(appContext).holidayDao(),
            remote = CalendarRemoteDataSource.crear(),
        )
    }

    companion object {
        @Volatile
        private var instancia: VamosPuesDependencias? = null

        fun obtener(context: Context): VamosPuesDependencias {
            return instancia ?: synchronized(this) {
                instancia ?: VamosPuesDependencias(context.applicationContext).also {
                    instancia = it
                }
            }
        }
    }
}
