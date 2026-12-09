package com.example.vamospues.data.remote.vamospues.lobbies.write

import com.example.vamospues.data.lobbies.LobbyLecturas
import com.example.vamospues.data.lobbies.ParticipacionComandos
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.ApiData
import com.example.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.example.vamospues.model.Categoria
import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.ParticipanteVisible
import com.example.vamospues.model.ResumenLobby
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.model.estado.PendienteModeracion
import com.example.vamospues.ui.screens.detalle.AccionDetalle
import com.example.vamospues.ui.screens.detalle.accionPorDefecto
import com.example.vamospues.ui.screens.detalle.detalleLobbyUi
import com.example.vamospues.ui.screens.detalle.mensajeListadoParticipantes
import com.example.vamospues.ui.screens.detalle.participantesVisibles
import com.example.vamospues.ui.screens.detalle.validarElegibilidadAccion
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime

class DetalleLobbyRemotoTest {

    private val fechaPrueba = LocalDateTime.of(2027, 8, 10, 15, 0, 0)

    private val resumenPrueba = ResumenLobby(
        id = "lobby-1",
        titulo = "Partida de Ajedrez",
        descripcion = "Casual",
        fechaHora = fechaPrueba,
        cupoMaximo = 4,
        estado = Activo(),
        organizadorId = "org-1",
        categoriaId = "cat-1",
        tipoAcceso = TipoAcceso.AUTOMATICO,
        visibilidad = Visibilidad.PUBLICO,
        nivel = NivelHabilidad.PRINCIPIANTE,
        categoria = "Ajedrez",
        organizador = "Juan Carlos",
        nombreLugar = "Club de Ajedrez",
        participantesConfirmados = 2,
    )

    private val detallePrueba = DetalleLobbyRemoto(
        resumen = resumenPrueba,
        direccion = "Av. 16 de Julio",
        referencia = "Piso 2",
        participantesVisibles = listOf(
            ParticipanteVisible(
                lobbyId = "lobby-1",
                usuarioId = "org-1",
                fechaUnion = Instant.now(),
                estado = EstadoParticipacion.CONFIRMADA,
                checkInRealizado = false,
                nombre = "Juan Carlos",
            ),
            ParticipanteVisible(
                lobbyId = "lobby-1",
                usuarioId = "user-2",
                fechaUnion = Instant.now(),
                estado = EstadoParticipacion.CONFIRMADA,
                checkInRealizado = false,
                nombre = "Maria Lopez",
            ),
        ),
    )

    @Test
    fun ensambladorComponeDetalleConCategoriasYParticipaciones() = runBlocking {
        val fakedLobbyLecturas = object : LobbyLecturas {
            override suspend fun listarCategorias(): ApiCallResult<List<Categoria>> = ApiCallResult.Success(200, ApiData(true, "OK", "", emptyList()), null)
            override suspend fun obtenerCategoria(categoriaId: String): ApiCallResult<Categoria> = ApiCallResult.Success(200, ApiData(true, "OK", "", Categoria("cat-1", "Ajedrez Remoto", false)), null)
            override suspend fun listarLobbies(): ApiCallResult<List<ResumenLobby>> = ApiCallResult.Success(200, ApiData(true, "OK", "", emptyList()), null)
            override suspend fun obtenerLobby(lobbyId: String, usuarioId: String): ApiCallResult<DetalleLobbyRemoto> = ApiCallResult.Success(
                200,
                ApiData(true, "OK", "", DetalleLobbyRemoto(resumenPrueba.copy(categoria = null), "Av. 16 de Julio", "Piso 2", null)),
                null,
            )
            override suspend fun listarPorCategoria(categoriaId: String): ApiCallResult<List<ResumenLobby>> = ApiCallResult.Success(200, ApiData(true, "OK", "", emptyList()), null)
            override suspend fun listarDetalleAdministrativo(): ApiCallResult<List<ResumenLobby>> = ApiCallResult.Success(200, ApiData(true, "OK", "", emptyList()), null)
            override suspend fun listarPublicosActivos(): ApiCallResult<List<ResumenLobby>> = ApiCallResult.Success(200, ApiData(true, "OK", "", emptyList()), null)
            override suspend fun listarMisLobbies(usuarioId: String): ApiCallResult<List<ResumenLobby>> = ApiCallResult.Success(200, ApiData(true, "OK", "", emptyList()), null)
        }

        var resultadoPart: ApiCallResult<List<ParticipanteVisible>> =
            ApiCallResult.Success(200, ApiData(true, "OK", "", detallePrueba.participantesVisibles), null)
        val fakedParticipaciones = object : ParticipacionComandos {
            override suspend fun listarParticipaciones(lobbyId: String, usuarioId: String) = resultadoPart
            override suspend fun participar(lobbyId: String, usuarioId: String, codigoInvitacion: String?) = error("Not needed")
            override suspend fun cancelarParticipacion(lobbyId: String, usuarioId: String) = error("Not needed")
            override suspend fun resolverSolicitud(lobbyId: String, usuarioId: String, participanteId: String, aprobar: Boolean) = error("Not needed")
            override suspend fun eliminarParticipacion(lobbyId: String, usuarioId: String) = error("Not needed")
        }

        val ensamblador = DetalleLobbyEnsamblador(fakedLobbyLecturas, fakedParticipaciones)
        val result = ensamblador.ensamblarDetalle("lobby-1", "user-2")

        assertTrue(result is ApiCallResult.Success)
        val success = result as ApiCallResult.Success
        val ensamblado = success.data.payload!!

        assertEquals("lobby-1", ensamblado.resumen.id)
        assertEquals("Ajedrez Remoto", ensamblado.resumen.categoria)
        assertEquals(2, ensamblado.participantesVisibles?.size)

        resultadoPart = ApiCallResult.Success(200, ApiData(true, "OK", "", emptyList()), null)
        val conListaVacia = ensamblador.ensamblarDetalle("lobby-1", "user-2") as ApiCallResult.Success
        assertEquals(emptyList<ParticipanteVisible>(), conListaVacia.data.payload?.participantesVisibles)
        assertEquals(2, conListaVacia.data.payload?.resumen?.participantesConfirmados)

        for (fallo in listOf(
            ApiCallResult.Failure(ApiFailureKind.BUSINESS, 403),
            ApiCallResult.Failure(ApiFailureKind.IO),
        )) {
            resultadoPart = fallo
            val sinLista = ensamblador.ensamblarDetalle("lobby-1", "user-2") as ApiCallResult.Success
            val detalle = requireNotNull(sinLista.data.payload)
            assertNull(detalle.participantesVisibles)
            assertEquals(2, detalle.resumen.participantesConfirmados)
        }
    }

    @Test
    fun mappersUiMapeanDetalleRemotoAContenido() {
        val hoy = LocalDate.of(2027, 8, 10)
        val uiModel = detalleLobbyUi(detallePrueba, "Pedro Gomez", hoy)

        assertEquals("lobby-1", uiModel.id)
        assertEquals("Partida de Ajedrez", uiModel.titulo)
        assertEquals("Juan Carlos", uiModel.organizador)
        assertEquals(null, uiModel.karmaOrganizador) // El contrato no expone karma
        assertEquals(2, uiModel.confirmados) // Conteo independiente del servidor
        assertEquals(4, uiModel.cupoMaximo)
        assertEquals(2, uiModel.cuposDisponibles)
        assertEquals(2, uiModel.participantes?.size)
    }

    @Test
    fun uiDistingueListaVaciaDeNoDisponibleSinInventarFilas() {
        val vacia = detalleLobbyUi(detallePrueba.copy(participantesVisibles = emptyList()), "Pedro", fechaPrueba.toLocalDate())
        val noDisponible = detalleLobbyUi(detallePrueba.copy(participantesVisibles = null), "Pedro", fechaPrueba.toLocalDate())

        assertEquals("No hay participantes visibles.", mensajeListadoParticipantes(vacia))
        assertEquals("Lista de participantes no disponible.", mensajeListadoParticipantes(noDisponible))
        for (modelo in listOf(vacia, noDisponible)) {
            assertTrue(participantesVisibles(modelo, AccionDetalle.PENDIENTE).isEmpty())
            assertEquals(2, modelo.confirmados)
            assertEquals(2, modelo.cuposDisponibles)
        }
    }

    @Test
    fun accionPorDefectoDiferenciaOrganizadorYParticipantes() {
        // Organizador -> CHECK_IN el día del evento
        val accionOrg = accionPorDefecto(detallePrueba, "org-1")
        assertEquals(AccionDetalle.CHECK_IN, accionOrg)

        // Participante confirmado -> CHECK_IN
        val accionPart = accionPorDefecto(detallePrueba, "user-2")
        assertEquals(AccionDetalle.CHECK_IN, accionPart)

        // Usuario sin participar en lobby público -> UNIRME
        val accionNuevo = accionPorDefecto(detallePrueba, "user-3")
        assertEquals(AccionDetalle.UNIRME, accionNuevo)

        // Lobby pendiente de moderación -> EN_REVISION
        val detallePendiente = detallePrueba.copy(resumen = resumenPrueba.copy(estado = PendienteModeracion()))
        assertEquals(AccionDetalle.EN_REVISION, accionPorDefecto(detallePendiente, "user-3"))
    }

    @Test
    fun validarElegibilidadVerificaInactivosYFechas() {
        val hoy = LocalDate.of(2027, 8, 10)

        // Usuario inactivo -> error
        val errInactivo = validarElegibilidadAccion(detallePrueba, "user-3", usuarioActivo = false, fechaActual = hoy)
        assertEquals("Tu cuenta no está activa para realizar esta acción.", errInactivo)

        // Usuario activo uniéndose -> sin error
        val errActivo = validarElegibilidadAccion(detallePrueba, "user-3", usuarioActivo = true, fechaActual = hoy)
        assertNull(errActivo)

        // Intentar check-in antes del día del evento -> restricción
        val fechaDistanta = LocalDate.of(2027, 8, 1)
        val errDia = validarElegibilidadAccion(detallePrueba, "org-1", usuarioActivo = true, fechaActual = fechaDistanta)
        assertEquals("El check-in solo está disponible el día del evento.", errDia)
    }
}
