package com.example.vamospues.data

import android.content.Context
import com.example.vamospues.data.lobbies.LobbiesRepository
import com.example.vamospues.data.local.calendar.CalendarDatabase
import com.example.vamospues.data.local.lobby.IdentidadLocalDao
import com.example.vamospues.data.local.VamosPuesDatabase
import com.example.vamospues.data.remote.calendar.CalendarRemoteDataSource
import com.example.vamospues.data.local.weather.WeatherDatabase
import com.example.vamospues.data.remote.qr.QrRemoteDataSource
import com.example.vamospues.data.remote.weather.WeatherRemoteDataSource
import com.example.vamospues.data.local.location.LocationDatabase
import com.example.vamospues.data.remote.location.LocationRemoteDataSource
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
    val identidadesDePrueba = IdentidadesDePrueba(database, identidadLocal)
    val lobbyRepository: LobbiesRepository = LobbyRepository(
        database = database,
        identidadLocal = identidadLocal,
        autoridadModeracion = com.example.vamospues.data.lobbies.AutoridadModeracionPorRol(
            if (com.example.vamospues.BuildConfig.DEBUG) setOf(IdentidadesDePrueba.ID_REVISOR) else emptySet(),
        ),
    )
    val qrRepository: QrRepository = QrRepository(
        remoteDataSource = QrRemoteDataSource.crear(),
        cacheDir = File(appContext.cacheDir, "qr_demo"),
    )

    val locationRepository: LocationRepository by lazy {
        LocationRepository(
            LocationDatabase.obtener(appContext).locationCacheDao(),
            LocationRemoteDataSource.crear(),
        )
    }

    val calendarRepository: CalendarRepository by lazy {
        CalendarRepository(
            dao = CalendarDatabase.getInstance(appContext).holidayDao(),
            remote = CalendarRemoteDataSource.crear(),
        )
    }

    val weatherRepository: WeatherRepository by lazy {
        WeatherRepository(
            dao = WeatherDatabase.obtener(appContext).weatherCacheDao(),
            remote = WeatherRemoteDataSource.crear(),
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
