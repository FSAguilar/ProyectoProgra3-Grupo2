package com.upb.vamospues.data.chat

import com.upb.vamospues.data.auth.AuthRepository
import com.upb.vamospues.data.auth.CoordinadorSesion
import com.upb.vamospues.data.auth.EstadoSesion
import com.upb.vamospues.data.remote.vamospues.chat.ChatRemoteDataSource
import com.upb.vamospues.data.remote.vamospues.chat.EnviarMensajeDto
import com.upb.vamospues.data.remote.vamospues.chat.ObtenerMensajesDto
import com.upb.vamospues.data.remote.vamospues.chat.aDto
import com.upb.vamospues.data.remote.vamospues.chat.aModelo
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import java.time.DateTimeException

internal class RemoteChatRepository(
    private val remoto: ChatRemoteDataSource,
    private val auth: AuthRepository,
    private val coordinador: CoordinadorSesion,
) : ChatRepository {
    private val invalidaciones = MutableSharedFlow<String>(extraBufferCapacity = 1)

    override fun observarSesion() = combine(auth.observarSesion(), coordinador.estadoSesion) { autenticada, estado ->
        val actor = (estado as? EstadoSesion.Activa)?.usuario
        actor?.let { coordinador.identidadPara(it) }?.takeIf { it === autenticada }
    }.distinctUntilChanged { anterior, nueva -> anterior === nueva }

    override fun observarInvalidaciones(lobbyId: String) = invalidaciones.filter { it == lobbyId }.map { Unit }

    override fun invalidar(lobbyId: String) { invalidaciones.tryEmit(lobbyId) }

    override suspend fun obtener(
        sesion: UsuarioAutenticado, lobbyId: String, antes: CursorChat?, despues: CursorChat?,
    ) = consultar(sesion, { remoto.obtener(sesion, ObtenerMensajesDto(lobbyId, antes?.aDto(), despues?.aDto())) }) {
        it.aModelo(lobbyId)
    }

    override suspend fun enviar(
        sesion: UsuarioAutenticado, lobbyId: String, mensajeId: String, texto: String,
    ) = consultar(sesion, { remoto.enviar(sesion, EnviarMensajeDto(lobbyId, mensajeId, texto)) }) {
        it.aModelo(lobbyId).also { mensaje -> require(mensaje.autorId == sesion.uid && mensaje.id == mensajeId) }
    }

    private suspend fun vigente(sesion: UsuarioAutenticado): Boolean {
        val actor = (coordinador.estadoSesion.value as? EstadoSesion.Activa)?.usuario ?: return false
        return coordinador.identidadPara(actor) === sesion
    }

    private suspend fun <D, M> consultar(
        sesion: UsuarioAutenticado, ejecutar: suspend () -> ApiCallResult<D>, convertir: (D) -> M,
    ): Resultado<RespuestaChat<M>> {
        if (!vigente(sesion)) return Resultado.Exito(RespuestaChat.SinAcceso)
        val resultado = ejecutar()
        currentCoroutineContext().ensureActive()
        if (!vigente(sesion)) return Resultado.Exito(RespuestaChat.SinAcceso)

        return when (resultado) {
            is ApiCallResult.Success -> try {
                Resultado.Exito(RespuestaChat.Datos(convertir(requireNotNull(resultado.data.payload))))
            } catch (_: IllegalArgumentException) {
                Resultado.Error("El servidor devolvió datos de chat inválidos.")
            } catch (_: DateTimeException) {
                Resultado.Error("El servidor devolvió una fecha de mensaje inválida.")
            }
            is ApiCallResult.Failure -> when {
                resultado.data?.code in setOf("CHAT_BLOCKED", "CHAT_READ_ONLY") ->
                    Resultado.Exito(RespuestaChat.Revalidar)
                resultado.data?.code in setOf("USER_NOT_FOUND", "LOBBY_NOT_FOUND", "UNAUTHENTICATED",
                    "EMAIL_NOT_VERIFIED", "USER_INACTIVE", "FORBIDDEN") ||
                    resultado.httpStatus in setOf(401, 403) -> Resultado.Exito(RespuestaChat.SinAcceso)
                resultado.data?.code == "RATE_LIMITED" -> Resultado.Error("Espera un momento antes de enviar otro mensaje.")
                resultado.data?.code == "INVALID_MESSAGE" -> Resultado.Error("Escribe un mensaje válido de hasta 2000 caracteres.")
                resultado.data?.code == "ALREADY_EXISTS" -> Resultado.Error("El identificador del mensaje ya está en uso.")
                resultado.kind == ApiFailureKind.IO -> Resultado.Error("Comprueba tu conexión e inténtalo de nuevo.")
                else -> Resultado.Error("El chat no está disponible en este momento.")
            }
        }
    }
}
