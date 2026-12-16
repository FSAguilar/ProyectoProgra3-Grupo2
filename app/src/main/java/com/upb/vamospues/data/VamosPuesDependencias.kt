package com.upb.vamospues.data

import android.content.Context
import com.upb.vamospues.Config
import com.upb.vamospues.data.chat.ChatRepository
import com.upb.vamospues.data.chat.RemoteChatRepository
import com.upb.vamospues.data.remote.vamospues.chat.ChatRemoteDataSource
import com.upb.vamospues.data.auth.NotificadorAccesoRestringido
import kotlinx.coroutines.flow.MutableSharedFlow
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
import com.upb.vamospues.data.local.location.LocationDatabase
import com.upb.vamospues.data.remote.location.LocationRemoteDataSource
import java.io.File

/** Contenedor de la sesión remota y las cachés independientes de la aplicación. */
class VamosPuesDependencias private constructor(appContext: Context) {
    private val refrescarSesion = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    fun actualizarSesion() {
        refrescarSesion.tryEmit(Unit)
    }

    private val alcanceSesion = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    val authRepository: FirebaseAuthRepository by lazy { FirebaseAuthRepository(FirebaseAuth.getInstance()) }
    val sesionRepository: CoordinadorSesion by lazy {
        CoordinadorSesion(
            auth = authRepository,
            perfiles = PerfilRemotoRetrofit.crear(authRepository),
            alcance = alcanceSesion,
            solicitudesActualizacion = refrescarSesion,
        )
    }
    val authViewModelFactory: ViewModelProvider.Factory by lazy {
        AuthViewModelFactory(authRepository, sesionRepository)
    }
    private val demoRepository by lazy {
        val database = com.upb.vamospues.data.local.VamosPuesDatabase.obtenerInstancia(appContext)
        val identidad = object : IdentidadLocal {
            override fun observarUsuarioActual() = kotlinx.coroutines.flow.flowOf(FakeData.usuarioActual)
            override suspend fun obtenerUsuarioActual() = FakeData.usuarioActual
        }
        identidad to LobbyRepository(database, identidad)
    }
    val identidadLocal: IdentidadLocal get() = if (Config.MODO_DEMO) demoRepository.first else sesionRepository
    val lobbyRepository: LobbiesRepository by lazy {
        if (Config.MODO_DEMO) demoRepository.second else RemoteLobbyRepository.crear(
            sesionRepository,
            authRepository,
            sesionRepository::identidadPara,
            NotificadorAccesoRestringido(::actualizarSesion),
        )
    }

    val chatRepository: ChatRepository by lazy {
        RemoteChatRepository(ChatRemoteDataSource.crear(authRepository), authRepository, sesionRepository)
    }

    val gestionContenido: com.upb.vamospues.data.remote.vamospues.moderacion.GestionContenidoRepository by lazy {
        val retrofit = com.upb.vamospues.data.remote.RetrofitClient.crearVamosPuesAutenticado(
            NotificadorAccesoRestringido(::actualizarSesion),
        )
        com.upb.vamospues.data.remote.vamospues.moderacion.GestionContenidoRepository(
            retrofit.create(com.upb.vamospues.data.remote.vamospues.moderacion.GestionContenidoApi::class.java),
            authRepository, sesionRepository,
        )
    }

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
