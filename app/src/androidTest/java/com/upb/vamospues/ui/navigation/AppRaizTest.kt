package com.upb.vamospues.ui.navigation

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.upb.vamospues.data.auth.EstadoSesion
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.ui.screens.auth.AuthFormularioUiState
import com.upb.vamospues.ui.screens.auth.AuthViewModelContract
import com.upb.vamospues.ui.screens.auth.AuthViewModelDemo
import com.upb.vamospues.ui.screens.auth.EventoAuth
import com.upb.vamospues.ui.theme.MyApplicationTheme
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppRaizTest {
    @get:Rule
    val regla = createComposeRule()

    private fun mostrar(auth: AuthViewModelContract) {
        regla.setContent { MyApplicationTheme { AppRaiz(auth) } }
    }

    @Test
    fun sinSesionMuestraLoginYValidaAntesDeEnviar() {
        mostrar(AuthViewModelDemo(inicial = EstadoSesion.SinSesion, latenciaMs = 0))
        regla.onNodeWithText("Iniciar sesión").assertExists()
        regla.onNodeWithText("Correo electrónico").performTextInput("hola")
        regla.onNodeWithText("Contraseña").performTextInput("secreta")
        regla.onNode(hasText("Entrar") and hasClickAction()).performClick()
        regla.onNodeWithText("Escribe un correo válido.").assertExists()
        regla.onNode(barraInferior("Explorar")).assertDoesNotExist()
    }

    @Test
    fun loginAbreLaAppYCerrarSesionDesmontaElGrafoProtegido() {
        mostrar(AuthViewModelDemo(inicial = EstadoSesion.SinSesion, latenciaMs = 0))
        regla.onNodeWithText("Correo electrónico").performTextInput("ana@example.test")
        regla.onNodeWithText("Contraseña").performTextInput("secreta")
        regla.onNode(hasText("Entrar") and hasClickAction()).performClick()
        regla.esperar(barraInferior("Perfil"))

        regla.onNode(barraInferior("Perfil")).performClick()
        regla.esperar(hasContentDescription("Cerrar sesión"))
        regla.onNode(hasContentDescription("Cerrar sesión")).performClick()

        regla.esperar(hasText("Iniciar sesión"))
        regla.onNode(barraInferior("Perfil")).assertDoesNotExist()
        regla.onNode(barraInferior("Explorar")).assertDoesNotExist()
    }

    @Test
    fun cambiarDeCuentaReiniciaLaNavegacionProtegida() {
        val auth = AuthControlable(EstadoSesion.Activa(Usuario("uid-a", "Ana", "a@example.test")))
        mostrar(auth)
        regla.esperar(barraInferior("Perfil"))
        regla.onNode(barraInferior("Perfil")).performClick()
        regla.esperar(barraInferior("Perfil") and isSelected())

        auth.sesion.value = EstadoSesion.Activa(Usuario("uid-b", "Bruno", "b@example.test"))
        regla.esperar(barraInferior("Explorar") and isSelected())
        regla.onNode(barraInferior("Perfil") and isSelected()).assertDoesNotExist()
    }

    @Test
    fun registroConContrasenasDistintasNoEnviaYLuegoPideCompletarPerfil() {
        mostrar(AuthViewModelDemo(inicial = EstadoSesion.SinSesion, latenciaMs = 0))
        regla.onNodeWithText("¿No tienes cuenta? Crear una cuenta").performClick()
        regla.esperar(hasText("Nombre"))
        regla.onNodeWithText("Nombre").performTextInput("Nueva Persona")
        regla.onNodeWithText("Correo electrónico").performTextInput("nueva@example.test")
        regla.onNodeWithText("Contraseña").performTextInput("secreta")
        regla.onNodeWithText("Confirmar contraseña").performTextInput("otra123")
        regla.onNode(hasText("Crear cuenta") and hasClickAction()).performClick()
        regla.onNodeWithText("Las contraseñas no coinciden.").assertExists()

        regla.onNodeWithText("Confirmar contraseña").performTextInput("x") // al editar se limpia el aviso
        regla.onNodeWithText("Las contraseñas no coinciden.").assertDoesNotExist()
    }

    @Test
    fun perfilFaltanteSeCompletaYEntraALaApp() {
        val identidad = UsuarioAutenticado("uid-nuevo", "nueva@example.test")
        mostrar(AuthViewModelDemo(inicial = EstadoSesion.RequierePerfil(identidad), latenciaMs = 0))
        regla.onNodeWithText("Completa tu perfil").assertExists()
        regla.onNode(hasText("Continuar") and hasClickAction()).performClick()
        regla.onNodeWithText("Escribe tu nombre.").assertExists()
        regla.onNodeWithText("Nombre").performTextInput("Nueva Persona")
        regla.onNode(hasText("Continuar") and hasClickAction()).performClick()
        regla.esperar(barraInferior("Explorar"))
    }

    @Test
    fun recuperacionMuestraUnMensajeGenerico() {
        mostrar(AuthViewModelDemo(inicial = EstadoSesion.SinSesion, latenciaMs = 0))
        regla.onNodeWithText("Olvidé mi contraseña").performClick()
        regla.esperar(hasText("Recuperar contraseña"))
        regla.onNodeWithText("Correo electrónico").performTextInput("quien@example.test")
        regla.onNode(hasText("Enviar enlace") and hasClickAction()).performClick()
        regla.esperar(hasText("Si el correo corresponde a una cuenta", substring = true))
    }

    @Test
    fun cuentaRestringidaSoloPermiteSalir() {
        mostrar(AuthViewModelDemo(inicial = EstadoSesion.Restringida(EstadoCuenta.SUSPENDIDA), latenciaMs = 0))
        regla.onNodeWithText("Cuenta suspendida").assertExists()
        regla.onNode(barraInferior("Explorar")).assertDoesNotExist()
        regla.onNode(hasText("Cerrar sesión") and hasClickAction()).performClick()
        regla.esperar(hasText("Iniciar sesión"))
    }

    @Test
    fun errorDeSesionPermiteReintentarSinAbrirLaApp() {
        mostrar(AuthViewModelDemo(inicial = EstadoSesion.Error("No pudimos cargar tu perfil."), latenciaMs = 0))
        regla.onNodeWithText("No pudimos cargar tu perfil.").assertExists()
        regla.onNode(barraInferior("Explorar")).assertDoesNotExist()
        regla.onNode(hasText("Reintentar") and hasClickAction()).performClick()
        regla.esperar(barraInferior("Explorar"))
    }

    @Test
    fun cargandoNoMuestraNiLoginNiApp() {
        mostrar(AuthControlable(EstadoSesion.Cargando))
        regla.onNodeWithText("Verificando tu sesión…").assertExists()
        regla.onNodeWithText("Iniciar sesión").assertDoesNotExist()
        regla.onNode(barraInferior("Explorar")).assertDoesNotExist()
    }

    /** Elemento de la barra inferior: pestaña con su etiqueta y acción de clic. */
    private fun barraInferior(etiqueta: String): SemanticsMatcher = hasText(etiqueta) and hasClickAction() and
        SemanticsMatcher.keyIsDefined(SemanticsProperties.Selected)

    private fun ComposeContentTestRule.esperar(matcher: SemanticsMatcher) {
        waitUntil(timeoutMillis = 5_000) { onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }
    }
}

private class AuthControlable(inicial: EstadoSesion) : AuthViewModelContract {
    override val formulario = MutableStateFlow(AuthFormularioUiState())
    override val sesion = MutableStateFlow(inicial)
    override val eventos: Flow<EventoAuth> = emptyFlow()

    override fun cambiarEmail(email: String) = Unit
    override fun cambiarNombre(nombre: String) = Unit
    override fun iniciarSesion(contrasena: String) = Unit
    override fun registrar(contrasena: String) = Unit
    override fun recuperarContrasena() = Unit
    override fun completarPerfil() = Unit
    override fun reintentar() = Unit
    override fun cerrarSesion() {
        sesion.value = EstadoSesion.SinSesion
    }
}
