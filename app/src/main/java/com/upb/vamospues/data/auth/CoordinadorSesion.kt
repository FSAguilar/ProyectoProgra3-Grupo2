package com.upb.vamospues.data.auth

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
                        consultar(nueva, perfiles::obtenerMiPerfil)
                    }
                }
                carga?.start()
            }
        }
        alcance.launch {
            solicitudesActualizacion.collect {
                val carga = synchronized(bloqueo) {
                    val actual = identidad
                    if (actual != null && estado.value != EstadoSesion.Cargando) {
                        consultar(actual, perfiles::obtenerMiPerfil)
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
        if (limpio.isEmpty()) return Resultado.Error("Ingresa tu nombre.")
        val operacion = synchronized(bloqueo) {
            val pendiente = estado.value as? EstadoSesion.RequierePerfil
                ?: return Resultado.Error("No hay un perfil pendiente de completar.")
            consultar(pendiente.identidad) { perfiles.crearMiPerfil(it, limpio) }
        }
        return esperar(operacion)
    }

    override suspend fun reintentar(): Resultado<Unit> {
        val operacion = synchronized(bloqueo) {
            val actual = identidad ?: return Resultado.Error("No hay una sesión disponible para actualizar.")
            consultar(actual, perfiles::obtenerMiPerfil)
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

    // Se llama con el bloqueo adquirido, antes de que empiece la E/S.
    private fun consultar(
        actual: UsuarioAutenticado,
        cargar: suspend (UsuarioAutenticado) -> Resultado<PerfilPrivado?>,
    ): Deferred<Resultado<Unit>> {
        invalidar(EstadoSesion.Cargando)
        val version = generacion
        return alcance.async(start = CoroutineStart.LAZY) {
            if (auth.obtenerUsuarioActual() !== actual) throw CancellationException("La sesión cambió.")
            val respuesta = try {
                cargar(actual)
            } catch (cancelada: CancellationException) {
                throw cancelada
            } catch (_: Exception) {
                Resultado.Error("No se pudo consultar el perfil.")
            }
            val identidadVigente = auth.obtenerUsuarioActual()
            currentCoroutineContext().ensureActive()
            synchronized(bloqueo) {
                if (version != generacion || identidadVigente !== actual) {
                    throw CancellationException("La sesión cambió.")
                }
                val siguiente = when (respuesta) {
                    is Resultado.Error -> EstadoSesion.Error(respuesta.mensaje)
                    is Resultado.Exito -> cuandoSeRecibe(actual, respuesta.datos)
                }
                estado.value = siguiente
                if (siguiente is EstadoSesion.Error) Resultado.Error(siguiente.mensaje)
                else Resultado.Exito(Unit)
            }
        }.also { solicitud = it }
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
