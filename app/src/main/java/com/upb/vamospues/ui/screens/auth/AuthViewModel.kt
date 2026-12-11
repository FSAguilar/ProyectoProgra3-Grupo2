package com.upb.vamospues.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upb.vamospues.data.auth.AuthRepository
import com.upb.vamospues.data.auth.EstadoSesion
import com.upb.vamospues.data.auth.SesionRepository
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AuthViewModel(
    private val auth: AuthRepository,
    private val repositorioSesion: SesionRepository,
) : ViewModel(), AuthViewModelContract {
    private val estadoFormulario = MutableStateFlow(AuthFormularioUiState())
    override val formulario = estadoFormulario.asStateFlow()
    override val sesion = repositorioSesion.estadoSesion
    private val canalEventos = Channel<EventoAuth>(Channel.BUFFERED)
    override val eventos = canalEventos.receiveAsFlow()
    private var envio: Job? = null
    private var cerrandoSesion = false

    override fun cambiarEmail(email: String) {
        estadoFormulario.update { it.copy(email = email, error = null) }
    }

    override fun cambiarNombre(nombre: String) {
        estadoFormulario.update { it.copy(nombre = nombre, error = null) }
    }

    override fun iniciarSesion(contrasena: String) = conEmailValido { email ->
        conContrasenaValida(contrasena) { auth.iniciarSesion(email, contrasena) }
    }

    override fun registrar(contrasena: String) = conEmailValido { email ->
        conContrasenaValida(contrasena) {
            when (val alta = auth.registrar(email, contrasena)) {
                is Resultado.Error -> alta
                is Resultado.Exito -> enviarCorreo(alta.datos)
            }
        }
    }

    override fun recuperarContrasena() = conEmailValido { email ->
        enviar {
            auth.recuperarContrasena(email).also { resultado ->
                currentCoroutineContext().ensureActive()
                if (resultado is Resultado.Exito) canalEventos.send(EventoAuth.RecuperacionSolicitada)
            }
        }
    }

    override fun completarPerfil() {
        if (envio?.isActive == true) return
        val nombre = formulario.value.nombre.trim()
        if (nombre.length !in 2..80) {
            mostrarError("El nombre debe tener entre 2 y 80 caracteres.")
            return
        }
        enviar { repositorioSesion.completarPerfil(nombre) }
    }

    override fun reenviarVerificacion() {
        val pendiente = sesion.value as? EstadoSesion.VerificacionPendiente ?: return
        enviar { enviarCorreo(pendiente.identidad) }
    }

    private suspend fun enviarCorreo(identidad: com.upb.vamospues.model.UsuarioAutenticado): Resultado<Unit> =
        auth.enviarVerificacion(identidad).also {
            currentCoroutineContext().ensureActive()
            if (it is Resultado.Exito) {
                estadoFormulario.update { estado -> estado.copy(aviso = "Correo de verificación enviado.") }
            }
        }

    override fun reintentar() = enviar { repositorioSesion.reintentar() }

    override fun cerrarSesion() {
        if (cerrandoSesion) return
        cerrandoSesion = true
        envio?.cancel()
        envio = null
        estadoFormulario.value = AuthFormularioUiState()
        enviar {
            try {
                repositorioSesion.cerrarSesion()
            } finally {
                cerrandoSesion = false
            }
        }
    }

    private fun conContrasenaValida(contrasena: String, operacion: suspend () -> Resultado<*>) {
        when {
            contrasena.length < MIN_CONTRASENA ->
                mostrarError("La contraseña debe tener al menos $MIN_CONTRASENA caracteres.")
            contrasena.length > MAX_CONTRASENA ->
                mostrarError("La contraseña no puede superar $MAX_CONTRASENA caracteres.")
            else -> enviar(operacion)
        }
    }

    private inline fun conEmailValido(accion: (String) -> Unit) {
        if (envio?.isActive == true) return
        val email = formulario.value.email.trim()
        if (email.length <= MAX_EMAIL && EMAIL.matches(email)) accion(email)
        else mostrarError("Ingresa un correo electrónico válido.")
    }

    private fun enviar(operacion: suspend () -> Resultado<*>) {
        if (envio?.isActive == true) return
        estadoFormulario.update { it.copy(enviando = true, error = null, aviso = null) }
        val trabajo = viewModelScope.launch(start = CoroutineStart.LAZY) {
            try {
                val resultado = operacion()
                currentCoroutineContext().ensureActive()
                if (resultado is Resultado.Error) mostrarError(resultado.mensaje)
            } catch (cancelada: CancellationException) {
                throw cancelada
            } catch (_: Exception) {
                mostrarError("No se pudo completar la operación. Intenta de nuevo.")
            } finally {
                if (envio === coroutineContext[Job]) {
                    estadoFormulario.update { it.copy(enviando = false) }
                }
            }
        }
        envio = trabajo
        trabajo.start()
    }

    private fun mostrarError(mensaje: String) {
        estadoFormulario.update { it.copy(error = mensaje) }
    }

    private companion object {
        const val MIN_CONTRASENA = 6
        const val MAX_CONTRASENA = 4096
        const val MAX_EMAIL = 254
        val EMAIL = Regex("""[^\s@]+@[^\s@.]+(?:\.[^\s@.]+)+""")
    }
}
