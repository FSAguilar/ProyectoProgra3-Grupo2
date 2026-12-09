package com.example.vamospues.data

import android.content.Context
import com.example.vamospues.data.lobbies.IdentidadLocal
import com.example.vamospues.data.lobbies.LobbiesRepository
import com.example.vamospues.data.local.calendar.CalendarDatabase
import com.example.vamospues.data.remote.calendar.CalendarRemoteDataSource
import com.example.vamospues.data.local.weather.WeatherDatabase
import com.example.vamospues.data.remote.qr.QrRemoteDataSource
import com.example.vamospues.data.remote.weather.WeatherRemoteDataSource
import com.example.vamospues.data.remote.vamospues.usuarios.UsuariosRemoteDataSource
import com.example.vamospues.data.local.location.LocationDatabase
import com.example.vamospues.data.remote.location.LocationRemoteDataSource
import java.io.File

/** Contenedor de la sesión remota y las cachés independientes de la aplicación. */
class VamosPuesDependencias private constructor(appContext: Context) {
    private val sesionRemota by lazy { IdentidadPruebaRemota(UsuariosRemoteDataSource.crear()) }
    val identidadLocal: IdentidadLocal get() = sesionRemota
    val identidadesDePrueba: SelectorIdentidadPrueba get() = sesionRemota
    val lobbyRepository: LobbiesRepository by lazy { RemoteLobbyRepository.crear(sesionRemota) }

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
