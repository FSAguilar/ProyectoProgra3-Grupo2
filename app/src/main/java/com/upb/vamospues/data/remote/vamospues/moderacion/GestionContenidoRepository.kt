package com.upb.vamospues.data.remote.vamospues.moderacion

import com.google.gson.annotations.SerializedName
import com.upb.vamospues.data.auth.CoordinadorSesion
import com.upb.vamospues.data.auth.EstadoSesion
import com.upb.vamospues.data.auth.ProveedorIdToken
import com.upb.vamospues.data.mappers.codigoAEstadoParticipacion
import com.upb.vamospues.data.remote.vamospues.common.ApiCallExecutor
import com.upb.vamospues.data.remote.vamospues.common.ApiEnvelope
import com.upb.vamospues.data.remote.vamospues.common.SolicitudAutenticada
import com.upb.vamospues.data.remote.vamospues.common.validarYMapear
import com.upb.vamospues.data.remote.vamospues.lobbies.read.aResultadoLectura
import com.upb.vamospues.model.enums.EstadoParticipacion
import com.upb.vamospues.model.enums.EstadoReporte
import com.upb.vamospues.util.Resultado
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.POST
import java.time.Instant

enum class TipoContenido { LOBBY, MENSAJE }
enum class DecisionReporte { DESCARTAR, RESOLVER }

data class PerfilSolicitante(
    val id: String, val nombre: String, val karma: Int, val organizados: Int,
    val completados: Int, val solicitud: EstadoParticipacion,
)

data class ReporteRemoto(
    val id: String, val tipo: TipoContenido, val referencia: String, val motivo: String,
    val creadoEn: Instant, val estado: EstadoReporte, val evidencia: String? = null,
    val detalle: String? = null, val motivoResolucion: String? = null,
)

data class ReportesRemotos(val reportes: List<ReporteRemoto>, val siguiente: String?)

internal data class PerfilSolicitanteDto(
    @SerializedName("id") val id: String?,
    @SerializedName("nombre") val nombre: String?,
    @SerializedName("reputacionKarma") val karma: Int?,
    @SerializedName("lobbiesOrganizados") val organizados: Int?,
    @SerializedName("actividadesCompletadas") val completados: Int?,
    @SerializedName("estadoParticipacion") val estado: String?,
) {
    fun aDominio(usuarioId: String): PerfilSolicitante {
        require(id == usuarioId)
        return PerfilSolicitante(usuarioId, requireNotNull(nombre).also { require(it.isNotBlank()) },
            requireNotNull(karma), requireNotNull(organizados).also { require(it >= 0) },
            requireNotNull(completados).also { require(it >= 0) }, codigoAEstadoParticipacion(requireNotNull(estado)))
    }
}

internal data class ReporteRemotoDto(
    @SerializedName("id") val id: String?,
    @SerializedName("tipo") val tipo: String?,
    @SerializedName("referencia") val referencia: String?,
    @SerializedName("motivo") val motivo: String?,
    @SerializedName("creadoEn") val creadoEn: String?,
    @SerializedName("estado") val estado: String?,
    @SerializedName("evidencia") val evidencia: String?,
    @SerializedName("detalle") val detalle: String?,
    @SerializedName("motivoResolucion") val motivoResolucion: String?,
) {
    fun aDominio(): ReporteRemoto = ReporteRemoto(
        requireNotNull(id).also { require(it.isNotBlank()) }, TipoContenido.valueOf(requireNotNull(tipo)),
        requireNotNull(referencia), requireNotNull(motivo), Instant.parse(requireNotNull(creadoEn)),
        EstadoReporte.valueOf(requireNotNull(estado)), evidencia, detalle, motivoResolucion,
    )
}

internal data class ReportesRemotosDto(
    @SerializedName("reportes") val reportes: List<ReporteRemotoDto?>?,
    @SerializedName("siguiente") val siguiente: String?,
)

internal data class ReporteGuardadoDto(
    @SerializedName("id") val id: String?,
    @SerializedName("estado") val estado: String?,
)

internal interface GestionContenidoApi {
    @POST("functions/vp2-get-perfil-publico")
    suspend fun perfil(@Body datos: SolicitudAutenticada<Map<String, String>>): Response<ApiEnvelope<PerfilSolicitanteDto>>
    @POST("functions/vp2-crear-reporte")
    suspend fun crear(@Body datos: SolicitudAutenticada<Map<String, String>>): Response<ApiEnvelope<ReporteGuardadoDto>>
    @POST("functions/vp2-get-reportes")
    suspend fun listar(@Body datos: SolicitudAutenticada<Map<String, String>>): Response<ApiEnvelope<ReportesRemotosDto>>
    @POST("functions/vp2-get-reporte")
    suspend fun detalle(@Body datos: SolicitudAutenticada<Map<String, String>>): Response<ApiEnvelope<ReporteRemotoDto>>
    @POST("functions/vp2-resolver-reporte")
    suspend fun resolver(@Body datos: SolicitudAutenticada<Map<String, String>>): Response<ApiEnvelope<ReporteGuardadoDto>>
}

class GestionContenidoRepository internal constructor(
    private val api: GestionContenidoApi,
    private val tokens: ProveedorIdToken,
    private val sesiones: CoordinadorSesion,
) {
    suspend fun perfil(lobby: String, usuario: String) =
        operar(mapOf("lobbyId" to lobby, "usuarioId" to usuario), 200, "OK", api::perfil) { it.aDominio(usuario) }

    suspend fun reportar(tipo: TipoContenido, id: String, motivo: String, detalle: String) =
        operar(mapOf("tipo" to tipo.name, "contenidoId" to id, "motivo" to motivo, "detalle" to detalle.trim()),
            201, "CREATED", api::crear) {
            require(!it.id.isNullOrBlank() && it.estado == "PENDIENTE")
        }

    suspend fun reportes(antes: String? = null) =
        operar(antes?.let { mapOf("antes" to it) }.orEmpty(), 200, "OK", api::listar) {
            ReportesRemotos(requireNotNull(it.reportes).map { dto -> requireNotNull(dto).aDominio() }, it.siguiente)
        }

    suspend fun reporte(id: String) =
        operar(mapOf("id" to id), 200, "OK", api::detalle) { it.aDominio().also { reporte -> require(reporte.id == id) } }

    suspend fun resolver(id: String, accion: DecisionReporte, motivo: String) =
        operar(mapOf("id" to id, "accion" to accion.name, "motivo" to motivo.trim()), 200, "UPDATED", api::resolver) {
            val esperado = if (accion == DecisionReporte.DESCARTAR) "DESCARTADO" else "RESUELTO"
            require(it.id == id && it.estado == esperado)
        }

    private suspend fun <D, T> operar(
        datos: Map<String, String>, estado: Int, codigo: String,
        llamar: suspend (SolicitudAutenticada<Map<String, String>>) -> Response<ApiEnvelope<D>>,
        mapear: (D) -> T,
    ): Resultado<T> {
        val actor = (sesiones.estadoSesion.value as? EstadoSesion.Activa)?.usuario
            ?: return Resultado.Error("Inicia sesión para continuar.")
        val identidad = sesiones.identidadPara(actor) ?: return Resultado.Error("Tu sesión ya no está disponible.")
        val token = when (val resultado = tokens.obtenerIdToken(identidad)) {
            is Resultado.Exito -> resultado.datos
            is Resultado.Error -> return resultado
        }
        val resultado = ApiCallExecutor.execute { llamar(SolicitudAutenticada(token, datos)) }
        if (sesiones.identidadPara(actor) !== identidad) return Resultado.Error("La sesión cambió. Vuelve a intentarlo.")
        return resultado.validarYMapear(estado, codigo, mapear).aResultadoLectura("completar la operación")
    }
}
