package com.upb.vamospues.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.upb.vamospues.data.auth.EstadoSesion
import com.upb.vamospues.model.Administrador
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.RolUsuario
import com.upb.vamospues.ui.screens.auth.AuthFormularioUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RaizNavegacionTest {
    private val identidad = UsuarioAutenticado("uid-a", "a@example.test")
    private val usuario = Usuario("uid-a", "Ana", "a@example.test")

    @Test
    fun soloLaSesionActivaAbreElAlcanceProtegido() {
        assertEquals("uid-a", claveAlcanceSesion(EstadoSesion.Activa(usuario)))
        listOf(
            EstadoSesion.Cargando,
            EstadoSesion.SinSesion,
            EstadoSesion.RequierePerfil(identidad),
            EstadoSesion.Restringida(EstadoCuenta.SUSPENDIDA),
            EstadoSesion.Restringida(EstadoCuenta.BANEADA),
            EstadoSesion.Error("Sin conexión"),
        ).forEach { estado -> assertNull("$estado no debe montar el grafo", claveAlcanceSesion(estado)) }
    }

    @Test
    fun cambiarDeCuentaCambiaLaClaveDelAlcance() {
        val otra = Usuario("uid-b", "Bruno", "b@example.test")
        assertEquals("uid-b", claveAlcanceSesion(EstadoSesion.Activa(otra)))
        // Mismo UID con rol actualizado conserva el alcance (no se pierde la navegación).
        val promovido = Usuario("uid-a", "Ana", "a@example.test", rol = RolUsuario.REVISOR)
        assertEquals(claveAlcanceSesion(EstadoSesion.Activa(usuario)), claveAlcanceSesion(EstadoSesion.Activa(promovido)))
    }

    @Test
    fun soloRevisorOAdministradorActivoVeLaColaDeRevision() {
        val casos = mapOf(
            Usuario("u", "U", "u@x.test", rol = RolUsuario.USUARIO) to false,
            Usuario("r", "R", "r@x.test", rol = RolUsuario.REVISOR) to true,
            Usuario("a", "A", "a@x.test", rol = RolUsuario.ADMINISTRADOR) to true,
            Administrador("adm", "Adm", "adm@x.test", nivelAcceso = 1) to true,
            Usuario("rs", "RS", "rs@x.test", estado = EstadoCuenta.SUSPENDIDA, rol = RolUsuario.REVISOR) to false,
            Usuario("ab", "AB", "ab@x.test", estado = EstadoCuenta.BANEADA, rol = RolUsuario.ADMINISTRADOR) to false,
            Usuario("us", "US", "us@x.test", estado = EstadoCuenta.SUSPENDIDA) to false,
        )
        casos.forEach { (candidato, esperado) ->
            assertEquals("${candidato.id} ${candidato.rol} ${candidato.estado}", esperado, candidato.puedeAccederRevision())
        }
    }

    @Test
    fun elErrorSoloSeMuestraEnLaPantallaQueHizoElEnvio() {
        val conError = AuthFormularioUiState(email = "a@example.test", error = "Correo o contraseña incorrectos.")
        assertEquals(conError, conError.paraRuta(RutasAuth.LOGIN, RutasAuth.LOGIN))
        val enRegistro = conError.paraRuta(RutasAuth.REGISTRO, RutasAuth.LOGIN)
        assertNull(enRegistro.error)
        assertEquals("a@example.test", enRegistro.email)
        assertNull(conError.paraRuta(RutasAuth.LOGIN, null).error)
        val sinError = AuthFormularioUiState(email = "a@example.test", enviando = true)
        assertSame(sinError, sinError.paraRuta(RutasAuth.RECUPERAR, RutasAuth.LOGIN))
    }

    @Test
    fun elAlmacenDeSesionSeReutilizaParaLaMismaCuentaYSeLimpiaAlCambiar() {
        val almacenes = AlmacenesDeSesion()
        val storeA = almacenes.para("uid-a")
        val vmA = vmEn(storeA)
        assertSame("Una rotación reutiliza el mismo almacén", storeA, almacenes.para("uid-a"))
        assertFalse(vmA.cerrado)

        val storeB = almacenes.para("uid-b")
        assertNotSame(storeA, storeB)
        assertTrue("Los ViewModels de la cuenta anterior se limpian", vmA.cerrado)

        val vmB = vmEn(storeB)
        almacenes.liberar()
        assertTrue("Cerrar sesión limpia los ViewModels de la cuenta", vmB.cerrado)
        assertNotSame("Volver a entrar con el mismo UID empieza de cero", storeB, almacenes.para("uid-b"))
    }

    private fun vmEn(store: ViewModelStore): VmPrueba {
        val dueno = object : ViewModelStoreOwner {
            override val viewModelStore = store
        }
        val fabrica = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = VmPrueba() as T
        }
        return ViewModelProvider(dueno, fabrica)[VmPrueba::class.java]
    }

    class VmPrueba : ViewModel() {
        var cerrado = false
            private set

        init {
            addCloseable { cerrado = true }
        }
    }
}
