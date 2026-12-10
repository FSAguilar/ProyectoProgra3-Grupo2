package com.upb.vamospues.data.auth

import com.google.android.gms.tasks.Task
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

class FirebaseAuthRepository(
    private val firebase: FirebaseAuth,
) : AuthRepository, ProveedorIdToken {
    private data class SesionSdk(val generacion: Long, val identidad: UsuarioAutenticado?)

    private val bloqueo = Any()
    private val autenticaciones = Mutex()
    private val sesiones = MutableStateFlow<SesionSdk?>(null)
    private var generacion = 0L
    private var autenticando = false
    private var salidaFallida = false

    override fun observarSesion(): Flow<UsuarioAutenticado?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener {
            synchronized(bloqueo) { if (!autenticando) sincronizarSesion() }
        }
        firebase.addAuthStateListener(listener)
        val emisor = launch {
            sesiones.filterNotNull().collect { send(it.identidad) }
        }
        awaitClose {
            firebase.removeAuthStateListener(listener)
            emisor.cancel()
        }
    }

    override suspend fun obtenerUsuarioActual(): UsuarioAutenticado? = synchronized(bloqueo) {
        if (autenticando) null else sincronizarSesion().identidad
    }

    override suspend fun iniciarSesion(email: String, contrasena: String): Resultado<UsuarioAutenticado> =
        autenticar("No se pudo iniciar sesión.") {
            firebase.signInWithEmailAndPassword(email, contrasena)
        }

    override suspend fun registrar(email: String, contrasena: String): Resultado<UsuarioAutenticado> =
        autenticar("No se pudo crear la cuenta.") {
            firebase.createUserWithEmailAndPassword(email, contrasena)
        }

    override suspend fun recuperarContrasena(email: String): Resultado<Unit> =
        try {
            firebase.sendPasswordResetEmail(email).await()
            Resultado.Exito(Unit)
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (_: FirebaseAuthInvalidUserException) {
            // Una cuenta ausente o deshabilitada recibe la misma respuesta visible.
            Resultado.Exito(Unit)
        } catch (_: Exception) {
            Resultado.Error("No se pudo procesar la recuperación. Intenta de nuevo.")
        }

    override suspend fun enviarVerificacion(identidad: UsuarioAutenticado): Resultado<Unit> =
        operarConUsuario(identidad, "No se pudo enviar el correo de verificación.") { usuario ->
            if (!usuario.isEmailVerified) usuario.sendEmailVerification().await()
        }

    override suspend fun comprobarCorreo(identidad: UsuarioAutenticado, recargar: Boolean): Resultado<Boolean> =
        operarConUsuario(identidad, "No se pudo comprobar el correo. Intenta de nuevo.") { usuario ->
            if (recargar) usuario.reload().await()
            val actual = synchronized(bloqueo) {
                if (autenticando || sincronizarSesion().identidad !== identidad) null
                else firebase.currentUser
            } ?: throw CancellationException("La sesión cambió.")
            if (!actual.isEmailVerified) {
                false
            } else {
                val token = actual.getIdToken(recargar).await()
                val vigente = if (!recargar && token.claims["email_verified"] != true) {
                    actual.getIdToken(true).await()
                } else token
                vigente.claims["email_verified"] == true
            }
        }

    private suspend fun <T> operarConUsuario(
        identidad: UsuarioAutenticado,
        mensaje: String,
        accion: suspend (FirebaseUser) -> T,
    ): Resultado<T> {
        val usuario = synchronized(bloqueo) {
            if (autenticando || sincronizarSesion().identidad !== identidad) null else firebase.currentUser
        } ?: return Resultado.Error(mensaje)
        return try {
            val dato = accion(usuario)
            currentCoroutineContext().ensureActive()
            synchronized(bloqueo) {
                if (!autenticando && sincronizarSesion().identidad === identidad) Resultado.Exito(dato)
                else Resultado.Error(mensaje)
            }
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (_: Exception) {
            Resultado.Error(mensaje)
        }
    }

    override suspend fun cerrarSesion(): Resultado<Unit> = synchronized(bloqueo) {
        generacion++
        sesiones.value = SesionSdk(generacion, null)
        try {
            firebase.signOut()
            salidaFallida = false
            Resultado.Exito(Unit)
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (_: Exception) {
            salidaFallida = true
            Resultado.Error("No se pudo cerrar la sesión. Intenta de nuevo.")
        }
    }

    override suspend fun obtenerIdToken(identidad: UsuarioAutenticado): Resultado<String> {
        val (sesion, usuario) = synchronized(bloqueo) {
            if (autenticando) return Resultado.Error(TOKEN_NO_DISPONIBLE)
            val actual = sincronizarSesion()
            val firebaseUser = firebase.currentUser
            if (actual.identidad !== identidad || firebaseUser?.uid != identidad.uid) {
                return Resultado.Error(TOKEN_NO_DISPONIBLE)
            }
            actual to firebaseUser
        }

        return try {
            val credencial = usuario.getIdToken(false).await()
            val token = credencial.token
            currentCoroutineContext().ensureActive()
            synchronized(bloqueo) {
                if (!autenticando && sincronizarSesion() === sesion &&
                    credencial.claims["email_verified"] == true && !token.isNullOrBlank()) {
                    Resultado.Exito(token)
                } else {
                    Resultado.Error(TOKEN_NO_DISPONIBLE)
                }
            }
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (_: Exception) {
            Resultado.Error(TOKEN_NO_DISPONIBLE)
        }
    }

    private suspend fun autenticar(
        mensaje: String,
        iniciar: () -> Task<AuthResult>,
    ): Resultado<UsuarioAutenticado> = autenticaciones.withLock {
        currentCoroutineContext().ensureActive()
        val intento = synchronized(bloqueo) {
            autenticando = true
            sesiones.value = SesionSdk(++generacion, null)
            generacion
        }
        var tarea: Task<AuthResult>? = null
        try {
            val operacion = iniciar().also { tarea = it }
            val resultado = operacion.await()
            currentCoroutineContext().ensureActive()
            synchronized(bloqueo) {
                if (intento != generacion) {
                    firebase.signOut()
                    Resultado.Error("La sesión cambió durante la autenticación.")
                } else {
                    autenticando = false
                    val usuario = firebase.currentUser?.aIdentidad()
                    if (usuario == null || usuario.uid != resultado.user?.uid) {
                        firebase.signOut()
                        Resultado.Error(mensaje)
                    } else {
                        salidaFallida = false
                        Resultado.Exito(requireNotNull(sincronizarSesion().identidad))
                    }
                }
            }
        } catch (cancelada: CancellationException) {
            // Cancelar await() no cancela necesariamente la operación de Firebase.
            // Conservamos el mutex hasta resolverla para impedir un login tardío.
            withContext(NonCancellable) {
                tarea?.let {
                    try {
                        it.await()
                        synchronized(bloqueo) { firebase.signOut() }
                    } catch (limpieza: Exception) {
                        cancelada.addSuppressed(limpieza)
                    }
                }
            }
            throw cancelada
        } catch (_: FirebaseAuthWeakPasswordException) {
            Resultado.Error("La contraseña no cumple la política de seguridad.")
        } catch (_: Exception) {
            Resultado.Error(mensaje)
        } finally {
            synchronized(bloqueo) {
                autenticando = false
                sincronizarSesion()
            }
        }
    }

    // Las identidades se reutilizan solo dentro de una generación. El proveedor
    // compara instancias para que una solicitud vieja no use el token de un nuevo login.
    private fun sincronizarSesion(): SesionSdk {
        val identidad = if (salidaFallida) null else firebase.currentUser?.aIdentidad()
        val anterior = sesiones.value
        if (anterior != null && anterior.generacion == generacion && anterior.identidad == identidad) {
            return anterior
        }
        return SesionSdk(++generacion, identidad).also { sesiones.value = it }
    }

    private fun FirebaseUser.aIdentidad(): UsuarioAutenticado? =
        email?.takeIf { it.isNotBlank() }?.let { UsuarioAutenticado(uid, it) }

    private companion object {
        const val TOKEN_NO_DISPONIBLE = "No se pudo obtener una credencial de sesión vigente."
    }
}
