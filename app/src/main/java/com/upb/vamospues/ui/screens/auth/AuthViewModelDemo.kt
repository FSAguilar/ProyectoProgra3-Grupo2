package com.upb.vamospues.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upb.vamospues.data.FakeData
import com.upb.vamospues.data.auth.EstadoSesion
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.RolUsuario
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Implementación de [AuthViewModelContract] solo para el modo demo, las previews y las pruebas de UI.
 * No usa red, Firebase ni almacenamiento: todo vive en memoria y nunca guarda la contraseña.
 *
 * En modo demo arranca con la sesión de [FakeData.usuarioActual]. Algunos correos fuerzan variantes:
 * `suspendida@…`, `baneada@…`, `revisor@…`, `admin@…`, `sinperfil@…` y `error@…`.
 */
class AuthViewModelDemo(
    inicial: EstadoSesion = EstadoSesion.Activa(FakeData.usuarioActual),
    private val latenciaMs: Long = LATENCIA_DEMO_MS,
) : ViewModel(), AuthViewModelContract {

    private val _formulario = MutableStateFlow(AuthFormularioUiState())
    override val formulario: StateFlow<AuthFormularioUiState> = _formulario.asStateFlow()

    private val _sesion = MutableStateFlow(inicial)
    override val sesion: StateFlow<EstadoSesion> = _sesion.asStateFlow()

    private val _eventos = Channel<EventoAuth>(Channel.BUFFERED)
    override val eventos: Flow<EventoAuth> = _eventos.receiveAsFlow()

    private var operacion: Job? = null

    override fun cambiarEmail(email: String) = _formulario.update { it.copy(email = email, error = null) }

    override fun cambiarNombre(nombre: String) = _formulario.update { it.copy(nombre = nombre, error = null) }

    override fun iniciarSesion(contrasena: String) {
        val email = _formulario.value.email.trim()
        val invalido = validarCorreo(email) ?: validarContrasena(contrasena)
        ejecutar(invalido) { _sesion.value = sesionDemoPara(email) }
    }

    override fun registrar(contrasena: String) {
        val estado = _formulario.value
        val email = estado.email.trim()
        val invalido = validarNombre(estado.nombre) ?: validarCorreo(email) ?: validarContrasena(contrasena)
        ejecutar(invalido) {
            // El registro solo crea la identidad: el perfil se completa en un paso aparte (RequierePerfil).
            _sesion.value = EstadoSesion.RequierePerfil(UsuarioAutenticado(uidDemo(email), email))
        }
    }

    override fun recuperarContrasena() {
        val email = _formulario.value.email.trim()
        ejecutar(validarCorreo(email)) { _eventos.send(EventoAuth.RecuperacionSolicitada) }
    }

    override fun completarPerfil() {
        val identidad = (_sesion.value as? EstadoSesion.RequierePerfil)?.identidad ?: return
        val nombre = _formulario.value.nombre.trim()
        ejecutar(validarNombre(nombre)) {
            _sesion.value = EstadoSesion.Activa(Usuario(identidad.uid, nombre, identidad.email))
        }
    }

    override fun reintentar() {
        if (_sesion.value !is EstadoSesion.Error) return
        ejecutar(null) { _sesion.value = EstadoSesion.Activa(FakeData.usuarioActual) }
    }

    override fun cerrarSesion() {
        operacion?.cancel()
        _formulario.value = AuthFormularioUiState()
        _sesion.value = EstadoSesion.SinSesion
    }

    /** Ignora el doble envío y muestra el error de validación sin simular red. */
    private fun ejecutar(errorValidacion: String?, accion: suspend () -> Unit) {
        if (_formulario.value.enviando) return
        if (errorValidacion != null) {
            _formulario.update { it.copy(error = errorValidacion) }
            return
        }
        _formulario.update { it.copy(enviando = true, error = null) }
        operacion = viewModelScope.launch {
            delay(latenciaMs)
            accion()
            _formulario.update { it.copy(enviando = false) }
        }
    }

    private fun sesionDemoPara(email: String): EstadoSesion {
        val identidad = UsuarioAutenticado(uidDemo(email), email)
        return when (email.substringBefore('@').lowercase()) {
            "suspendida" -> EstadoSesion.Restringida(EstadoCuenta.SUSPENDIDA)
            "baneada" -> EstadoSesion.Restringida(EstadoCuenta.BANEADA)
            "sinperfil" -> EstadoSesion.RequierePerfil(identidad)
            "error" -> EstadoSesion.Error("No pudimos cargar tu perfil. Revisa tu conexión.")
            "revisor" -> EstadoSesion.Activa(
                Usuario(identidad.uid, "Revisora demo", email, rol = RolUsuario.REVISOR),
            )
            "admin" -> EstadoSesion.Activa(FakeData.administrador)
            else -> EstadoSesion.Activa(FakeData.usuarioActual)
        }
    }

    private fun uidDemo(email: String) = "demo-" + email.lowercase().hashCode().toUInt().toString(16)

    companion object {
        const val LATENCIA_DEMO_MS = 600L
    }
}

private val PatronCorreo = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
private const val LONGITUD_MINIMA_CONTRASENA = 6

internal fun validarCorreo(email: String): String? =
    if (PatronCorreo.matches(email)) null else "Escribe un correo válido."

internal fun validarContrasena(contrasena: String): String? =
    if (contrasena.length >= LONGITUD_MINIMA_CONTRASENA) null
    else "La contraseña debe tener al menos $LONGITUD_MINIMA_CONTRASENA caracteres."

internal fun validarNombre(nombre: String): String? =
    if (nombre.isNotBlank()) null else "Escribe tu nombre."
