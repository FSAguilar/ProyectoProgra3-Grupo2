package com.example.vamospues.data

import com.example.vamospues.BuildConfig
import com.example.vamospues.data.lobbies.IdentidadLocal
import com.example.vamospues.data.lobbies.LobbiesRepository
import com.example.vamospues.data.lobbies.LobbyComandos
import com.example.vamospues.data.lobbies.LobbyLecturas
import com.example.vamospues.data.lobbies.ModeracionComandos
import com.example.vamospues.data.lobbies.ParticipacionComandos
import com.example.vamospues.data.lobbies.PublicacionPendiente
import com.example.vamospues.data.lobbies.SolicitudCrearLobby
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.lobbies.read.LobbyLecturasRemotas
import com.example.vamospues.data.remote.vamospues.lobbies.read.aResultadoDetalle
import com.example.vamospues.data.remote.vamospues.lobbies.read.aResultadoLectura
import com.example.vamospues.data.remote.vamospues.lobbies.write.DetalleLobbyEnsamblador
import com.example.vamospues.data.remote.vamospues.lobbies.write.LobbiesWriteRemoteDataSource
import com.example.vamospues.data.remote.vamospues.lobbies.write.RemoteLobbyComandos
import com.example.vamospues.data.remote.vamospues.moderacion.ModeracionRemoteDataSource
import com.example.vamospues.data.remote.vamospues.moderacion.RemoteModeracionComandos
import com.example.vamospues.data.remote.vamospues.participaciones.ParticipacionComandosRemotos
import com.example.vamospues.data.remote.vamospues.participaciones.ParticipacionesRemoteDataSource
import com.example.vamospues.data.remote.vamospues.usuarios.UsuariosRemoteDataSource
import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.Usuario
import com.example.vamospues.model.enums.EstadoCuenta
import com.example.vamospues.util.Resultado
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

private const val SIN_SESION = "Selecciona un perfil de prueba para continuar."
private const val SESION_CAMBIO = "La sesión cambió. Vuelve a cargar los datos."
private const val SIN_PERMISO_REVISION = "No tienes autorización para revisar lobbies."

@OptIn(ExperimentalCoroutinesApi::class)
class RemoteLobbyRepository(
    private val identidad: IdentidadLocal,
    private val lecturas: LobbyLecturas,
    private val lobbies: LobbyComandos,
    private val moderacion: ModeracionComandos,
    private val participaciones: ParticipacionComandos,
    private val detalle: DetalleLobbyEnsamblador,
) : LobbiesRepository {
    private val revision = MutableStateFlow(0L)

    override fun observarCategorias() = refrescar {
        lecturas.listarCategorias().aResultadoLectura("cargar las categorías")
    }

    override fun observarPublicosActivos() = refrescar {
        lecturas.listarPublicosActivos().aResultadoLectura("cargar los lobbies")
    }

    override fun observarMisLobbies() = refrescarPorActor { actor ->
        if (actor == null) {
            Resultado.Exito(emptyList())
        } else {
            when (val resultado = lecturas.listarMisLobbies(actor.id).aResultadoLectura("cargar tus lobbies")) {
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
            else -> when (val resultado = protegido { moderacion.listarPendientes(actor.id).aResultadoLectura("cargar los lobbies pendientes") }) {
                is Resultado.Error -> resultado
                is Resultado.Exito -> Resultado.Exito(resultado.datos.map {
                    PublicacionPendiente(it.resumen.id, it.resumen.titulo, it.resumen.descripcion)
                })
            }
        }
    }

    override suspend fun crearLobby(solicitud: SolicitudCrearLobby) =
        escribir("crear el lobby") { actor -> lobbies.crearLobby(actor.id, solicitud) }

    override suspend fun actualizarLobby(lobbyId: String, solicitud: SolicitudCrearLobby) =
        escribir("actualizar el lobby") { actor -> lobbies.actualizarLobby(lobbyId, actor.id, solicitud) }

    override suspend fun eliminarLobby(lobbyId: String) =
        escribir("eliminar el lobby") { actor -> lobbies.eliminarLobby(lobbyId, actor.id) }

    override suspend fun revisarLobby(lobbyId: String, aprobar: Boolean) =
        escribir("revisar el lobby", requiereRevisor = true) { actor ->
            moderacion.revisarLobby(lobbyId, actor.id, aprobar)
        }

    override suspend fun participar(lobbyId: String, codigoInvitacion: String?) =
        escribir("registrar tu participación", { it.estado }) { actor ->
            participaciones.participar(lobbyId, actor.id, codigoInvitacion)
        }

    override suspend fun cancelarParticipacion(lobbyId: String) =
        escribir("cancelar tu participación", { it.estado }) { actor ->
            participaciones.cancelarParticipacion(lobbyId, actor.id)
        }

    override suspend fun resolverSolicitud(lobbyId: String, participanteId: String, aprobar: Boolean) =
        escribir("resolver la solicitud", { it.estado }) { actor ->
            participaciones.resolverSolicitud(lobbyId, actor.id, participanteId, aprobar)
        }

    private fun puedeRevisar(actor: Usuario): Boolean =
        BuildConfig.DEBUG && actor.id == IdentidadesDePrueba.ID_REVISOR && actor.estado == EstadoCuenta.ACTIVA

    private suspend fun consultarDetalle(lobbyId: String, actor: Usuario): Resultado<DetalleLobbyRemoto?> =
        protegido {
            when (val resultado = detalle.ensamblarDetalle(lobbyId, actor.id).aResultadoDetalle()) {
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
        // La identidad remota entrega la misma instancia durante una selección.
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
        fun crear(identidad: IdentidadPruebaRemota): RemoteLobbyRepository {
            val lecturas = LobbyLecturasRemotas.crear()
            val participaciones = ParticipacionComandosRemotos(ParticipacionesRemoteDataSource.crear())
            return RemoteLobbyRepository(
                identidad = identidad,
                lecturas = lecturas,
                lobbies = RemoteLobbyComandos(LobbiesWriteRemoteDataSource.crear()),
                moderacion = RemoteModeracionComandos(ModeracionRemoteDataSource.crear()),
                participaciones = participaciones,
                detalle = DetalleLobbyEnsamblador(lecturas, participaciones, UsuariosRemoteDataSource.crear()),
            )
        }
    }
}
