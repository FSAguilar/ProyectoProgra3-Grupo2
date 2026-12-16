package com.upb.vamospues.data

import com.upb.vamospues.data.lobbies.IdentidadLocal
import com.upb.vamospues.data.lobbies.LobbiesRepository
import com.upb.vamospues.data.lobbies.PublicacionPendiente
import com.upb.vamospues.data.lobbies.SolicitudCrearLobby
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.lobbies.read.LobbyLecturasRemotas
import com.upb.vamospues.data.remote.vamospues.lobbies.read.aResultadoDetalle
import com.upb.vamospues.data.remote.vamospues.lobbies.read.aResultadoLectura
import com.upb.vamospues.data.remote.vamospues.lobbies.write.DetalleLobbyEnsamblador
import com.upb.vamospues.data.remote.vamospues.lobbies.write.LobbiesWriteRemoteDataSource
import com.upb.vamospues.data.remote.vamospues.lobbies.write.RemoteLobbyComandos
import com.upb.vamospues.data.remote.vamospues.moderacion.ModeracionRemoteDataSource
import com.upb.vamospues.data.remote.vamospues.moderacion.RemoteModeracionComandos
import com.upb.vamospues.data.remote.vamospues.participaciones.ParticipacionComandosRemotos
import com.upb.vamospues.data.remote.vamospues.participaciones.ParticipacionesRemoteDataSource
import com.upb.vamospues.model.DetalleLobbyRemoto
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.data.auth.NotificadorAccesoRestringido
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.RolUsuario
import com.upb.vamospues.util.Resultado
import java.time.DateTimeException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update

private const val SIN_SESION = "Inicia sesión para continuar."
private const val SESION_CAMBIO = "La sesión cambió. Vuelve a cargar los datos."
private const val SIN_PERMISO_REVISION = "No tienes autorización para revisar lobbies."

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteLobbyRepository(
    private val identidad: IdentidadLocal,
    private val lecturas: LobbyLecturasRemotas,
    private val lobbies: RemoteLobbyComandos,
    private val moderacion: RemoteModeracionComandos,
    private val participaciones: ParticipacionComandosRemotos,
    private val detalle: DetalleLobbyEnsamblador,
    private val autenticado: Boolean = false,
    private val identidadAutenticada: suspend (Usuario) -> UsuarioAutenticado? = { null },
) : LobbiesRepository {
    private val revision = MutableStateFlow(0L)

    override fun observarCategorias() = if (autenticado) refrescarPorActor { actor ->
        lecturas.listarCategorias(actor?.let { identidadAutenticada(it) }).aResultadoLectura("cargar las categorías")
    } else refrescar {
        lecturas.listarCategorias().aResultadoLectura("cargar las categorías")
    }

    override fun observarPublicosActivos() = if (autenticado) refrescarPorActor { actor ->
        lecturas.listarPublicosActivos(actor?.let { identidadAutenticada(it) }).aResultadoLectura("cargar los lobbies")
    } else refrescar {
        lecturas.listarPublicosActivos().aResultadoLectura("cargar los lobbies")
    }

    override fun observarMisLobbies() = refrescarPorActor { actor ->
        if (actor == null) {
            Resultado.Exito(emptyList())
        } else {
            val lectura = if (autenticado) lecturas.listarMisLobbies(actor.id, identidadAutenticada(actor))
            else lecturas.listarMisLobbies(actor.id)
            when (val resultado = lectura.aResultadoLectura("cargar tus lobbies")) {
                is Resultado.Error -> resultado
                is Resultado.Exito -> Resultado.Exito(resultado.datos.map { it.copy(usuarioIdConsulta = actor.id) })
            }
        }
    }

    override fun observarLobby(lobbyId: String) = refrescarPorActor { actor ->
        if (actor == null) Resultado.Error(SIN_SESION) else consultarDetalle(lobbyId, actor)
    }

    override suspend fun obtenerLobby(lobbyId: String): Resultado<DetalleLobbyRemoto?> {
        val actor = identidad.obtenerUsuarioActual() ?: return Resultado.Error(SIN_SESION)
        val resultado = consultarDetalle(lobbyId, actor)
        return if (sesionVigente(actor)) resultado else Resultado.Error(SESION_CAMBIO)
    }

    override fun observarPendientesRevision() = refrescarPorActor { actor ->
        when {
            actor == null -> Resultado.Error(SIN_SESION)
            !puedeRevisar(actor) -> Resultado.Error(SIN_PERMISO_REVISION)
            else -> when (val resultado = protegido {
                (if (autenticado) moderacion.listarPendientesAutenticado(actor.id, identidadAutenticada(actor))
                else moderacion.listarPendientes(actor.id)).aResultadoLectura("cargar los lobbies pendientes")
            }) {
                is Resultado.Error -> resultado
                is Resultado.Exito -> Resultado.Exito(resultado.datos.map {
                    with(it.resumen) { PublicacionPendiente(id, titulo, descripcion, organizador, categoria, fechaHora) }
                })
            }
        }
    }

    override suspend fun crearLobby(solicitud: SolicitudCrearLobby) =
        escribir("crear el lobby") { actor -> if (autenticado) lobbies.crearLobbyAutenticado(actor.id, solicitud, identidadAutenticada(actor)) else lobbies.crearLobby(actor.id, solicitud) }

    override suspend fun actualizarLobby(lobbyId: String, solicitud: SolicitudCrearLobby) =
        escribir("actualizar el lobby") { actor -> if (autenticado) lobbies.actualizarLobbyAutenticado(lobbyId, actor.id, solicitud, identidadAutenticada(actor)) else lobbies.actualizarLobby(lobbyId, actor.id, solicitud) }

    override suspend fun eliminarLobby(lobbyId: String) =
        escribir("eliminar el lobby") { actor -> if (autenticado) lobbies.eliminarLobbyAutenticado(lobbyId, actor.id, identidadAutenticada(actor)) else lobbies.eliminarLobby(lobbyId, actor.id) }

    override suspend fun cancelarLobby(lobbyId: String) = escribir("cancelar el lobby") { actor ->
        lobbies.cancelarLobby(lobbyId, identidadAutenticada(actor))
    }

    override suspend fun revisarLobby(lobbyId: String, aprobar: Boolean) = revisarLobby(lobbyId, aprobar, null)

    override suspend fun revisarLobby(lobbyId: String, aprobar: Boolean, motivo: String?) =
        escribir("revisar el lobby", requiereRevisor = true) { actor ->
            if (autenticado) moderacion.revisarLobbyAutenticado(lobbyId, actor.id, aprobar, identidadAutenticada(actor), motivo)
            else moderacion.revisarLobby(lobbyId, actor.id, aprobar)
        }

    override suspend fun participar(lobbyId: String, codigoInvitacion: String?) =
        escribir("registrar tu participación", { it.estado }) { actor ->
            if (autenticado) participaciones.participarAutenticado(lobbyId, actor.id, codigoInvitacion, identidadAutenticada(actor))
            else participaciones.participar(lobbyId, actor.id, codigoInvitacion)
        }

    override suspend fun cancelarParticipacion(lobbyId: String) =
        escribir("cancelar tu participación", { it.estado }) { actor ->
            if (autenticado) participaciones.cancelarParticipacionAutenticado(lobbyId, actor.id, identidadAutenticada(actor))
            else participaciones.cancelarParticipacion(lobbyId, actor.id)
        }

    override suspend fun resolverSolicitud(lobbyId: String, participanteId: String, aprobar: Boolean) =
        escribir("resolver la solicitud", { it.estado }) { actor ->
            if (autenticado) participaciones.resolverSolicitudAutenticado(lobbyId, actor.id, participanteId, aprobar, identidadAutenticada(actor))
            else participaciones.resolverSolicitud(lobbyId, actor.id, participanteId, aprobar)
        }

    private fun puedeRevisar(actor: Usuario): Boolean =
        (actor.rol == RolUsuario.REVISOR || actor.rol == RolUsuario.ADMINISTRADOR) &&
            actor.estado == EstadoCuenta.ACTIVA

    private suspend fun consultarDetalle(lobbyId: String, actor: Usuario): Resultado<DetalleLobbyRemoto?> =
        protegido {
            val remoto = if (autenticado) detalle.ensamblarDetalle(lobbyId, actor.id, identidadAutenticada(actor))
            else detalle.ensamblarDetalle(lobbyId, actor.id)
            when (val resultado = remoto.aResultadoDetalle()) {
                is Resultado.Error -> resultado
                is Resultado.Exito -> Resultado.Exito(resultado.datos?.let {
                    it.copy(resumen = it.resumen.copy(usuarioIdConsulta = actor.id))
                })
            }
        }

    private fun <T> refrescar(consulta: suspend () -> Resultado<T>): Flow<Resultado<T>> =
        revision.flatMapLatest { flow { emit(consulta()) } }.buffer(0)

    private fun <T> refrescarPorActor(consulta: suspend (Usuario?) -> Resultado<T>): Flow<Resultado<T>> =
        combine(revision, identidad.observarUsuarioActual()) { _, actor -> actor }
            .flatMapLatest { actor ->
                flow {
                    val resultado = consulta(actor)
                    if (sesionVigente(actor)) emit(resultado)
                }
            }.buffer(0)

    private suspend fun sesionVigente(actor: Usuario?): Boolean {
        currentCoroutineContext().ensureActive()
        return identidad.obtenerUsuarioActual() === actor
    }

    private suspend fun <T> escribir(
        contexto: String,
        requiereRevisor: Boolean = false,
        comando: suspend (Usuario) -> ApiCallResult<T>,
    ): Resultado<T> = escribir(contexto, { it }, requiereRevisor, comando)

    private suspend fun <T, R> escribir(
        contexto: String,
        transformar: (T) -> R,
        requiereRevisor: Boolean = false,
        comando: suspend (Usuario) -> ApiCallResult<T>,
    ): Resultado<R> {
        val actor = identidad.obtenerUsuarioActual() ?: return Resultado.Error(SIN_SESION)
        if (actor.estado != EstadoCuenta.ACTIVA) return Resultado.Error("Tu cuenta no está activa.")
        if (requiereRevisor && !puedeRevisar(actor)) return Resultado.Error(SIN_PERMISO_REVISION)
        val resultado = protegido { comando(actor).aResultadoLectura(contexto) }
        if (resultado is Resultado.Exito) revision.update { it + 1 }
        if (!sesionVigente(actor)) return Resultado.Error(SESION_CAMBIO)
        return when (resultado) {
            is Resultado.Error -> resultado
            is Resultado.Exito -> Resultado.Exito(transformar(resultado.datos))
        }
    }

    private suspend fun <T> protegido(operacion: suspend () -> Resultado<T>): Resultado<T> =
        try {
            operacion()
        } catch (_: IllegalArgumentException) {
            Resultado.Error("VamosPues devolvió datos incompletos o inválidos.")
        } catch (_: DateTimeException) {
            Resultado.Error("VamosPues devolvió una fecha inválida.")
        }

    companion object {
        fun crear(
            identidad: IdentidadLocal,
            proveedorToken: com.upb.vamospues.data.auth.ProveedorIdToken,
            identidadAutenticada: suspend (Usuario) -> UsuarioAutenticado?,
            notificador: NotificadorAccesoRestringido,
        ): RemoteLobbyRepository {
            val retrofit = RetrofitClient.crearVamosPuesAutenticado(notificador)
            val lecturas = LobbyLecturasRemotas.crear(proveedorToken, retrofit)
            val participaciones = ParticipacionComandosRemotos(ParticipacionesRemoteDataSource.crear(proveedorToken, retrofit))
            return RemoteLobbyRepository(
                identidad = identidad,
                lecturas = lecturas,
                lobbies = RemoteLobbyComandos(LobbiesWriteRemoteDataSource.crear(proveedorToken, retrofit)),
                moderacion = RemoteModeracionComandos(ModeracionRemoteDataSource.crear(proveedorToken, retrofit)),
                participaciones = participaciones,
                detalle = DetalleLobbyEnsamblador(lecturas, participaciones),
                autenticado = true,
                identidadAutenticada = identidadAutenticada,
            )
        }
    }
}
