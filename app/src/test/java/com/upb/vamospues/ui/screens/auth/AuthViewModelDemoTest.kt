package com.upb.vamospues.ui.screens.auth

import com.upb.vamospues.data.FakeData
import com.upb.vamospues.data.auth.EstadoSesion
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.RolUsuario
import com.upb.vamospues.ui.navigation.puedeAccederRevision
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelDemoTest {
    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun sinSesion() = AuthViewModelDemo(inicial = EstadoSesion.SinSesion, latenciaMs = 100)

    @Test
    fun validaAntesDeEnviarSinCambiarLaSesion() = runTest(dispatcher) {
        val vm = sinSesion()
        vm.cambiarEmail("hola")
        vm.iniciarSesion("secreta")
        assertEquals("Escribe un correo válido.", vm.formulario.value.error)
        assertFalse(vm.formulario.value.enviando)

        vm.cambiarEmail("ana@example.test")
        assertNull("Escribir limpia el error", vm.formulario.value.error)
        vm.iniciarSesion("123")
        assertEquals("La contraseña debe tener al menos 6 caracteres.", vm.formulario.value.error)
        advanceUntilIdle()
        assertEquals(EstadoSesion.SinSesion, vm.sesion.value)
    }

    @Test
    fun loginExitosoPasaPorEnviandoYActivaLaSesionSinDobleEnvio() = runTest(dispatcher) {
        val vm = sinSesion()
        vm.cambiarEmail("ana@example.test")
        vm.iniciarSesion("secreta")
        assertTrue(vm.formulario.value.enviando)
        vm.iniciarSesion("secreta") // doble toque: se ignora
        advanceUntilIdle()
        val sesion = vm.sesion.value as EstadoSesion.Activa
        assertEquals(FakeData.usuarioActual.id, sesion.usuario.id)
        assertFalse(vm.formulario.value.enviando)
    }

    @Test
    fun registroRequierePerfilYCompletarloActivaComoUsuarioSinKarma() = runTest(dispatcher) {
        val vm = sinSesion()
        vm.cambiarEmail("nueva@example.test")
        vm.registrar("secreta")
        assertEquals("Escribe tu nombre.", vm.formulario.value.error)

        vm.cambiarNombre("Nueva Persona")
        vm.registrar("secreta")
        advanceUntilIdle()
        val pendiente = vm.sesion.value as EstadoSesion.RequierePerfil
        assertEquals("nueva@example.test", pendiente.identidad.email)

        vm.cambiarNombre("  ")
        vm.completarPerfil()
        assertEquals("Escribe tu nombre.", vm.formulario.value.error)
        vm.cambiarNombre("Nueva Persona")
        vm.completarPerfil()
        advanceUntilIdle()
        val activa = vm.sesion.value as EstadoSesion.Activa
        assertEquals(pendiente.identidad.uid, activa.usuario.id)
        assertEquals(RolUsuario.USUARIO, activa.usuario.rol)
        assertEquals(0, activa.usuario.reputacionKarma)
        assertFalse(activa.usuario.puedeAccederRevision())
    }

    @Test
    fun recuperarEmiteUnEventoGenericoSoloConCorreoValido() = runTest(dispatcher) {
        val vm = sinSesion()
        vm.cambiarEmail("x")
        vm.recuperarContrasena()
        assertEquals("Escribe un correo válido.", vm.formulario.value.error)

        vm.cambiarEmail("quien@example.test")
        vm.recuperarContrasena()
        advanceUntilIdle()
        assertEquals(EventoAuth.RecuperacionSolicitada, vm.eventos.first())
        assertEquals(EstadoSesion.SinSesion, vm.sesion.value)
    }

    @Test
    fun cerrarSesionCancelaElEnvioEnCursoYLimpiaElFormulario() = runTest(dispatcher) {
        val vm = AuthViewModelDemo(latenciaMs = 100)
        assertTrue(vm.sesion.value is EstadoSesion.Activa)
        vm.cerrarSesion()
        assertEquals(EstadoSesion.SinSesion, vm.sesion.value)

        vm.cambiarEmail("ana@example.test")
        vm.iniciarSesion("secreta")
        vm.cerrarSesion()
        advanceUntilIdle()
        assertEquals("Una respuesta tardía no reabre la sesión", EstadoSesion.SinSesion, vm.sesion.value)
        assertEquals(AuthFormularioUiState(), vm.formulario.value)
    }

    @Test
    fun correosDemoCubrenLasVariantesDeSesion() = runTest(dispatcher) {
        assertEquals(EstadoSesion.Restringida(EstadoCuenta.SUSPENDIDA), entrarCon("suspendida@example.test"))
        assertEquals(EstadoSesion.Restringida(EstadoCuenta.BANEADA), entrarCon("baneada@example.test"))
        assertTrue(entrarCon("sinperfil@example.test") is EstadoSesion.RequierePerfil)
        assertTrue(entrarCon("error@example.test") is EstadoSesion.Error)
        val revisor = entrarCon("revisor@example.test") as EstadoSesion.Activa
        assertTrue(revisor.usuario.puedeAccederRevision())
    }

    @Test
    fun reintentarDesdeErrorRecuperaLaSesion() = runTest(dispatcher) {
        val vm = AuthViewModelDemo(inicial = EstadoSesion.Error("Sin red"), latenciaMs = 100)
        vm.reintentar()
        assertTrue(vm.formulario.value.enviando)
        advanceUntilIdle()
        assertTrue(vm.sesion.value is EstadoSesion.Activa)
    }

    private fun TestScope.entrarCon(email: String): EstadoSesion {
        val vm = sinSesion()
        vm.cambiarEmail(email)
        vm.iniciarSesion("secreta")
        advanceUntilIdle()
        return vm.sesion.value
    }
}
