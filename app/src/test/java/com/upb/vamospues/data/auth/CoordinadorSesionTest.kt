package com.upb.vamospues.data.auth

import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.RolUsuario
import com.upb.vamospues.ui.screens.auth.AuthViewModel
import com.upb.vamospues.ui.screens.auth.EventoAuth
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CoordinadorSesionTest {
    private val identidad = UsuarioAutenticado("uid", "persona@example.test")
    private val perfil = PerfilPrivado("uid", "Persona", identidad.email, 0, EstadoCuenta.ACTIVA, RolUsuario.USUARIO)

    @Test
    fun restauraSinMostrarLoginNiEntregarActorAntesDeValidar() = runTest {
        val auth = AuthFake()
        val respuesta = CompletableDeferred<Resultado<PerfilPrivado?>>()
        val sesion = CoordinadorSesion(auth, PerfilFake(consultar = { respuesta.await() }), backgroundScope)

        assertEquals(EstadoSesion.Cargando, sesion.estadoSesion.value)
        auth.emitir(identidad)
        runCurrent()
        assertEquals(EstadoSesion.Cargando, sesion.estadoSesion.value)
        assertNull(sesion.obtenerUsuarioActual())

        respuesta.complete(Resultado.Exito(perfil))
        runCurrent()
        assertEquals(identidad.uid, sesion.obtenerUsuarioActual()?.id)
    }

    @Test
    fun reintentoRecuperaUnPerfilCreadoAntesDePerderLaRespuesta() = runTest {
        val auth = AuthFake()
        var guardado: PerfilPrivado? = null
        var creaciones = 0
        val perfiles = PerfilFake(
            consultar = { Resultado.Exito(guardado) },
            crear = { _, nombre ->
                creaciones++
                guardado = perfil.copy(nombre = nombre)
                Resultado.Error("Sin conexión")
            },
        )
        val sesion = CoordinadorSesion(auth, perfiles, backgroundScope)
        auth.emitir(identidad)
        runCurrent()
        assertEquals(EstadoSesion.RequierePerfil(identidad), sesion.estadoSesion.value)

        assertEquals(Resultado.Error("Sin conexión"), sesion.completarPerfil("  Ana  "))
        assertEquals(EstadoSesion.Error("Sin conexión"), sesion.estadoSesion.value)
        assertNull(sesion.obtenerUsuarioActual())
        assertEquals(Resultado.Exito(Unit), sesion.reintentar())
        assertEquals("Ana", sesion.obtenerUsuarioActual()?.nombre)
        assertEquals(1, creaciones)
    }

    @Test
    fun distingueFallosPerfilAjenoYCuentaRestringidaEnCadaActualizacion() = runTest {
        val auth = AuthFake()
        var respuesta: Resultado<PerfilPrivado?> = Resultado.Error("403")
        val refrescar = MutableSharedFlow<Unit>()
        val sesion = CoordinadorSesion(auth, PerfilFake(consultar = { respuesta }), backgroundScope, refrescar)
        auth.emitir(identidad)
        runCurrent()
        assertEquals(EstadoSesion.Error("403"), sesion.estadoSesion.value)

        respuesta = Resultado.Exito(perfil.copy(id = "otro"))
        refrescar.emit(Unit)
        runCurrent()
        assertTrue(sesion.estadoSesion.value is EstadoSesion.Error)
        assertNull(sesion.obtenerUsuarioActual())

        respuesta = Resultado.Exito(perfil.copy(rol = RolUsuario.REVISOR))
        assertEquals(Resultado.Exito(Unit), sesion.reintentar())
        assertEquals(RolUsuario.REVISOR, sesion.obtenerUsuarioActual()?.rol)

        respuesta = Resultado.Exito(perfil.copy(estado = EstadoCuenta.SUSPENDIDA))
        refrescar.emit(Unit)
        runCurrent()
        assertEquals(EstadoSesion.Restringida(EstadoCuenta.SUSPENDIDA), sesion.estadoSesion.value)
        assertNull(sesion.obtenerUsuarioActual())
    }

    @Test
    fun salirLimpiaElActorAntesDeEsperarAlProveedor() = runTest {
        val auth = AuthFake()
        val permitirSalida = CompletableDeferred<Unit>()
        auth.alSalir = { permitirSalida.await() }
        val sesion = CoordinadorSesion(auth, PerfilFake(consultar = { Resultado.Exito(perfil) }), backgroundScope)
        auth.emitir(identidad)
        runCurrent()
        assertEquals(identidad.uid, sesion.obtenerUsuarioActual()?.id)

        val salida = async { sesion.cerrarSesion() }
        runCurrent()
        assertEquals(EstadoSesion.SinSesion, sesion.estadoSesion.value)
        assertNull(sesion.obtenerUsuarioActual())
        assertEquals(identidad, auth.obtenerUsuarioActual())
        permitirSalida.complete(Unit)
        assertEquals(Resultado.Exito(Unit), salida.await())
    }

    @Test
    fun unaRespuestaTardiaNoReemplazaLaSesionNuevaInclusoConElMismoUid() = runTest {
        val auth = AuthFake()
        val tardia = CompletableDeferred<Unit>()
        var consultas = 0
        val perfiles = PerfilFake(consultar = {
            if (++consultas == 1) {
                withContext(NonCancellable) { tardia.await() }
                Resultado.Exito(perfil.copy(rol = RolUsuario.ADMINISTRADOR))
            } else {
                Resultado.Exito(perfil)
            }
        })
        val sesion = CoordinadorSesion(auth, perfiles, backgroundScope)
        auth.emitir(identidad)
        runCurrent()
        try {
            assertEquals(Resultado.Exito(Unit), sesion.cerrarSesion())
            auth.emitir(identidad.copy())
            runCurrent()
            assertEquals(RolUsuario.USUARIO, sesion.obtenerUsuarioActual()?.rol)
        } finally {
            tardia.complete(Unit)
            runCurrent()
        }
        assertEquals(RolUsuario.USUARIO, sesion.obtenerUsuarioActual()?.rol)
    }

    @Test
    fun cambioDirectoDeCuentaRetiraElActorPrevioMientrasSeValidaElNuevo() = runTest {
        val auth = AuthFake()
        val segunda = UsuarioAutenticado("otro", "otra@example.test")
        val validacion = CompletableDeferred<Resultado<PerfilPrivado?>>()
        val remoto = PerfilFake(consultar = {
            if (it.uid == identidad.uid) Resultado.Exito(perfil) else validacion.await()
        })
        val sesion = CoordinadorSesion(auth, remoto, backgroundScope)
        auth.emitir(identidad)
        runCurrent()
        assertEquals(identidad.uid, sesion.obtenerUsuarioActual()?.id)

        auth.emitir(segunda)
        runCurrent()
        assertEquals(EstadoSesion.Cargando, sesion.estadoSesion.value)
        assertNull(sesion.obtenerUsuarioActual())
        validacion.complete(Resultado.Exito(perfil.copy(id = segunda.uid, email = segunda.email)))
        runCurrent()
        assertEquals(segunda.uid, sesion.obtenerUsuarioActual()?.id)
    }

    @Test
    fun cancelarUnaActualizacionCancelaLaConsultaYLuegoPermiteReintentar() = runTest {
        val auth = AuthFake()
        var detenerConsulta = false
        var cancelada = false
        val bloqueo = CompletableDeferred<Unit>()
        val perfiles = PerfilFake(consultar = {
            if (detenerConsulta) {
                try {
                    bloqueo.await()
                } finally {
                    cancelada = true
                }
            }
            Resultado.Exito(perfil)
        })
        val sesion = CoordinadorSesion(auth, perfiles, backgroundScope)
        auth.emitir(identidad)
        runCurrent()
        detenerConsulta = true
        val actualizacion = async { sesion.reintentar() }
        runCurrent()
        actualizacion.cancelAndJoin()
        runCurrent()
        assertTrue(cancelada)
        assertNull(sesion.obtenerUsuarioActual())

        detenerConsulta = false
        assertEquals(Resultado.Exito(Unit), sesion.reintentar())
        assertEquals(identidad.uid, sesion.obtenerUsuarioActual()?.id)
    }

    @Test
    fun formularioValidaRegistroEvitaDobleEnvioYEmiteRecuperacionGenerica() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            val auth = AuthFake()
            val viewModel = AuthViewModel(auth, FakeSesionRepository())
            viewModel.registrar("corta")
            assertTrue(viewModel.formulario.value.error?.contains("correo") == true)
            viewModel.cambiarEmail(" persona@example.test ")
            viewModel.registrar("corta")
            assertTrue(viewModel.formulario.value.error?.contains("contraseña") == true)

            val continuar = CompletableDeferred<Unit>()
            auth.alRegistrar = { continuar.await() }
            viewModel.registrar("ejemplo-seguro")
            viewModel.registrar("ejemplo-seguro")
            runCurrent()
            assertEquals(1, auth.registros)
            assertTrue(viewModel.formulario.value.enviando)
            continuar.complete(Unit)
            runCurrent()
            assertEquals(false, viewModel.formulario.value.enviando)

            viewModel.recuperarContrasena()
            runCurrent()
            assertEquals(EventoAuth.RecuperacionSolicitada, viewModel.eventos.first())
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun verificacionBloqueaElPerfilHastaObtenerLaCredencialYConservaLaIdentidadOriginal() = runTest {
        val auth = AuthFake().apply { verificado = false }
        var consultas = 0
        val senales = MutableSharedFlow<Unit>()
        val sesion = CoordinadorSesion(auth, PerfilFake(consultar = {
            consultas++
            assertTrue(it === identidad)
            Resultado.Exito(perfil)
        }), backgroundScope, senales)
        auth.emitir(identidad)
        runCurrent()
        assertEquals(EstadoSesion.VerificacionPendiente(identidad), sesion.estadoSesion.value)
        assertEquals(0, consultas)
        assertNull(sesion.obtenerUsuarioActual())

        assertTrue(sesion.reintentar() is Resultado.Error)
        assertEquals(0, consultas)
        auth.verificado = true
        assertEquals(Resultado.Exito(Unit), sesion.reintentar())
        assertEquals(2, auth.recargas)
        val actor = requireNotNull(sesion.obtenerUsuarioActual())
        assertTrue(sesion.identidadPara(actor) === identidad)
        senales.emit(Unit)
        runCurrent()
        assertEquals(2, consultas)
        assertTrue(sesion.obtenerUsuarioActual() === actor)
        assertEquals(Resultado.Exito(Unit), sesion.cerrarSesion())
        assertNull(sesion.identidadPara(actor))
    }

    private class AuthFake : AuthRepository {
        private val eventos = MutableSharedFlow<UsuarioAutenticado?>(replay = 1, extraBufferCapacity = 4)
        private var actual: UsuarioAutenticado? = null
        var alSalir: suspend () -> Unit = {}
        var alRegistrar: suspend () -> Unit = {}
        var verificado = true
        var recargas = 0
        var registros = 0
            private set

        suspend fun emitir(identidad: UsuarioAutenticado?) {
            actual = identidad
            eventos.emit(identidad)
        }

        override fun observarSesion() = eventos
        override suspend fun obtenerUsuarioActual() = actual
        override suspend fun iniciarSesion(email: String, contrasena: String) =
            Resultado.Error("Inicio no configurado")

        override suspend fun registrar(email: String, contrasena: String): Resultado<UsuarioAutenticado> {
            registros++
            alRegistrar()
            return Resultado.Exito(UsuarioAutenticado("nuevo", email))
        }

        override suspend fun recuperarContrasena(email: String): Resultado<Unit> = Resultado.Exito(Unit)
        override suspend fun enviarVerificacion(identidad: UsuarioAutenticado): Resultado<Unit> = Resultado.Exito(Unit)

        override suspend fun comprobarCorreo(identidad: UsuarioAutenticado, recargar: Boolean): Resultado<Boolean> {
            if (recargar) recargas++
            return Resultado.Exito(verificado)
        }

        override suspend fun cerrarSesion(): Resultado<Unit> {
            alSalir()
            emitir(null)
            return Resultado.Exito(Unit)
        }
    }

    private class PerfilFake(
        private val consultar: suspend (UsuarioAutenticado) -> Resultado<PerfilPrivado?>,
        private val crear: suspend (UsuarioAutenticado, String) -> Resultado<PerfilPrivado> =
            { _, _ -> Resultado.Error("Creación no configurada") },
    ) : PerfilRemoto {
        override suspend fun obtenerMiPerfil(identidad: UsuarioAutenticado) = consultar(identidad)
        override suspend fun crearMiPerfil(identidad: UsuarioAutenticado, nombre: String) = crear(identidad, nombre)
        override suspend fun actualizarMiPerfil(identidad: UsuarioAutenticado, nombre: String) =
            Resultado.Error("Actualización no configurada")
    }
}
