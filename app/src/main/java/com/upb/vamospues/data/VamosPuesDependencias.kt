package com.upb.vamospues.data

import android.content.Context
import androidx.lifecycle.ViewModelProvider
import com.google.firebase.auth.FirebaseAuth
import com.upb.vamospues.data.auth.AuthViewModelFactory
import com.upb.vamospues.data.auth.CoordinadorSesion
import com.upb.vamospues.data.auth.FirebaseAuthRepository
import com.upb.vamospues.data.remote.vamospues.usuarios.PerfilRemotoRetrofit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.upb.vamospues.data.lobbies.IdentidadLocal
import com.upb.vamospues.data.lobbies.LobbiesRepository
import com.upb.vamospues.data.local.calendar.CalendarDatabase
import com.upb.vamospues.data.remote.calendar.CalendarRemoteDataSource
import com.upb.vamospues.data.local.weather.WeatherDatabase
import com.upb.vamospues.data.remote.qr.QrRemoteDataSource
import com.upb.vamospues.data.remote.weather.WeatherRemoteDataSource
import com.upb.vamospues.data.remote.vamospues.usuarios.UsuariosRemoteDataSource
import com.upb.vamospues.data.local.location.LocationDatabase
import com.upb.vamospues.data.remote.location.LocationRemoteDataSource
import java.io.File

/** Contenedor de la sesión remota y las cachés independientes de la aplicación. */
class VamosPuesDependencias private constructor(appContext: Context) {
    private val sesionRemota by lazy { IdentidadPruebaRemota(UsuariosRemoteDataSource.crear()) }
    private val alcanceSesion = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val authRepository: FirebaseAuthRepository by lazy { FirebaseAuthRepository(FirebaseAuth.getInstance()) }
    val sesionRepository: CoordinadorSesion by lazy {
        CoordinadorSesion(
            auth = authRepository,
            perfiles = PerfilRemotoRetrofit.crear(authRepository),
            alcance = alcanceSesion,
        )
    }
    val authViewModelFactory: ViewModelProvider.Factory by lazy {
        AuthViewModelFactory(authRepository, sesionRepository)
    }
    val identidadLocal: IdentidadLocal get() = sesionRepository
    val identidadesDePrueba: SelectorIdentidadPrueba get() = sesionRemota
    val lobbyRepository: LobbiesRepository by lazy { RemoteLobbyRepository.crear(sesionRepository, authRepository) }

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
