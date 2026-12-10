package com.upb.vamospues.data.auth

import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch

class CoordinadorSesion(
    private val auth: AuthRepository,
    private val perfiles: PerfilRemoto,
    private val alcance: CoroutineScope,
    solicitudesActualizacion: Flow<Unit> = emptyFlow(),
) : SesionRepository {
    private val bloqueo = Any()
    private val estado = MutableStateFlow<EstadoSesion>(EstadoSesion.Cargando)
    override val estadoSesion = estado.asStateFlow()
    private var identidad: UsuarioAutenticado? = null
    private var solicitud: Deferred<Resultado<Unit>>? = null
    private var generacion = 0L
    private var salidaPendiente = false

    init {
        alcance.launch {
            auth.observarSesion().collect { nueva ->
                if (auth.obtenerUsuarioActual() !== nueva) return@collect
                val carga = synchronized(bloqueo) {
                    val yaObservada = nueva === identidad &&
                        (nueva != null || estado.value != EstadoSesion.Cargando)
                    if (salidaPendiente || yaObservada) return@synchronized null
                    identidad = nueva
                    if (nueva == null) {
                        invalidar(EstadoSesion.SinSesion)
                        null
                    } else {
                        consultarPerfil(nueva, verificar = true)
                    }
                }
                carga?.start()
            }
        }
        alcance.launch {
            solicitudesActualizacion.collect {
                val carga = synchronized(bloqueo) {
                    val actual = identidad
                    if (actual != null && solicitud?.isActive != true &&
                        (estado.value is EstadoSesion.Activa || estado.value is EstadoSesion.Restringida)
                    ) {
                        consultarPerfil(actual, conservarPantalla = true)
                    } else {
                        null
                    }
                }
                carga?.start()
            }
        }
    }

    override suspend fun completarPerfil(nombre: String): Resultado<Unit> {
        val limpio = nombre.trim()
        if (limpio.length !in 2..80) return Resultado.Error("El nombre debe tener entre 2 y 80 caracteres.")
        val operacion = synchronized(bloqueo) {
            val pendiente = estado.value as? EstadoSesion.RequierePerfil
                ?: return Resultado.Error("No hay un perfil pendiente de completar.")
            consultar(pendiente.identidad) {
                estadoDelPerfil(it, perfiles.crearMiPerfil(it, limpio))
            }
        }
        return esperar(operacion)
    }

    override suspend fun reintentar(): Resultado<Unit> {
        val operacion = synchronized(bloqueo) {
            val actual = identidad ?: return Resultado.Error("No hay una sesión disponible para actualizar.")
            val comprobarCorreo = estado.value is EstadoSesion.VerificacionPendiente
            consultarPerfil(actual, verificar = true, recargar = comprobarCorreo, conservarPantalla = comprobarCorreo)
        }
        return esperar(operacion)
    }

    override suspend fun cerrarSesion(): Resultado<Unit> {
        synchronized(bloqueo) {
            identidad = null
            salidaPendiente = true
            invalidar(EstadoSesion.SinSesion)
        }
        val resultado = try {
            auth.cerrarSesion()
        } catch (cancelada: CancellationException) {
            throw cancelada
        } catch (_: Exception) {
            Resultado.Error("No se pudo cerrar la sesión. Intenta de nuevo.")
        }
        synchronized(bloqueo) {
            when (resultado) {
                is Resultado.Exito -> salidaPendiente = false
                is Resultado.Error -> estado.value = EstadoSesion.Error(resultado.mensaje)
            }
        }
        return resultado
    }

    suspend fun identidadPara(actor: Usuario): UsuarioAutenticado? {
        val original = synchronized(bloqueo) {
            if ((estado.value as? EstadoSesion.Activa)?.usuario !== actor) null else identidad
        } ?: return null
        return original.takeIf { auth.obtenerUsuarioActual() === it }
    }

    private fun consultarPerfil(
        actual: UsuarioAutenticado,
        verificar: Boolean = false,
        recargar: Boolean = false,
        conservarPantalla: Boolean = false,
    ): Deferred<Resultado<Unit>> = consultar(actual, conservarPantalla) { identidadActual ->
        val correo = if (verificar) auth.comprobarCorreo(identidadActual, recargar) else Resultado.Exito(true)
        when (correo) {
            is Resultado.Error -> if (recargar) throw VerificacionNoDisponible(correo.mensaje)
                else EstadoSesion.Error(correo.mensaje)
            is Resultado.Exito -> if (correo.datos) estadoDelPerfil(identidadActual, perfiles.obtenerMiPerfil(identidadActual))
                else EstadoSesion.VerificacionPendiente(identidadActual)
        }
    }

    private fun estadoDelPerfil(actual: UsuarioAutenticado, respuesta: Resultado<PerfilPrivado?>): EstadoSesion =
        when (respuesta) {
            is Resultado.Error -> EstadoSesion.Error(respuesta.mensaje)
            is Resultado.Exito -> cuandoSeRecibe(actual, respuesta.datos)
        }

    private class VerificacionNoDisponible(message: String) : Exception(message)

    // Se llama con el bloqueo adquirido, antes de que empiece la E/S.
    private fun consultar(
        actual: UsuarioAutenticado,
        conservarPantalla: Boolean = false,
        cargar: suspend (UsuarioAutenticado) -> EstadoSesion,
    ): Deferred<Resultado<Unit>> {
        val anterior = estado.value
        invalidar(if (conservarPantalla) anterior else EstadoSesion.Cargando)
        val version = generacion
        return alcance.async(start = CoroutineStart.LAZY) {
            if (auth.obtenerUsuarioActual() !== actual) throw CancellationException("La sesión cambió.")
            val respuesta = try {
                cargar(actual)
            } catch (cancelada: CancellationException) {
                throw cancelada
            } catch (error: VerificacionNoDisponible) {
                synchronized(bloqueo) {
                    if (version == generacion) estado.value = EstadoSesion.VerificacionPendiente(actual)
                }
                return@async Resultado.Error(error.message.orEmpty())
            } catch (_: Exception) {
                EstadoSesion.Error("No se pudo consultar el perfil.")
            }
            val identidadVigente = auth.obtenerUsuarioActual()
            currentCoroutineContext().ensureActive()
            synchronized(bloqueo) {
                if (version != generacion || identidadVigente !== actual) {
                    throw CancellationException("La sesión cambió.")
                }
                estado.value = if (conservarPantalla) conservarActor(anterior, respuesta) else respuesta
                when {
                    respuesta is EstadoSesion.Error -> Resultado.Error(respuesta.mensaje)
                    recargaPendiente(anterior, respuesta) -> Resultado.Error("El correo aún no está verificado.")
                    else -> Resultado.Exito(Unit)
                }
            }
        }.also { solicitud = it }
    }

    private fun recargaPendiente(anterior: EstadoSesion, siguiente: EstadoSesion): Boolean =
        anterior is EstadoSesion.VerificacionPendiente && siguiente is EstadoSesion.VerificacionPendiente

    private fun conservarActor(anterior: EstadoSesion, siguiente: EstadoSesion): EstadoSesion {
        val anteriorUsuario = (anterior as? EstadoSesion.Activa)?.usuario ?: return siguiente
        val nuevo = (siguiente as? EstadoSesion.Activa)?.usuario ?: return siguiente
        return if (anteriorUsuario.id == nuevo.id && anteriorUsuario.nombre == nuevo.nombre &&
            anteriorUsuario.email == nuevo.email && anteriorUsuario.rol == nuevo.rol &&
            anteriorUsuario.reputacionKarma == nuevo.reputacionKarma
        ) anterior else siguiente
    }

    private fun cuandoSeRecibe(actual: UsuarioAutenticado, perfil: PerfilPrivado?): EstadoSesion = when {
        perfil == null -> EstadoSesion.RequierePerfil(actual)
        perfil.id != actual.uid || perfil.email.isBlank() || perfil.nombre.isBlank() ->
            EstadoSesion.Error("El servidor devolvió un perfil inválido.")
        perfil.estado != EstadoCuenta.ACTIVA -> EstadoSesion.Restringida(perfil.estado)
        else -> EstadoSesion.Activa(perfil.aUsuario())
    }

    private fun invalidar(siguiente: EstadoSesion) {
        generacion++
        solicitud?.cancel()
        solicitud = null
        estado.value = siguiente
    }

    private suspend fun esperar(operacion: Deferred<Resultado<Unit>>): Resultado<Unit> =
        try {
            operacion.await()
        } catch (cancelada: CancellationException) {
            synchronized(bloqueo) {
                if (solicitud === operacion && estado.value == EstadoSesion.Cargando) {
                    invalidar(EstadoSesion.Error("La actualización del perfil se interrumpió."))
                } else {
                    operacion.cancel()
                }
            }
            throw cancelada
        }
}
