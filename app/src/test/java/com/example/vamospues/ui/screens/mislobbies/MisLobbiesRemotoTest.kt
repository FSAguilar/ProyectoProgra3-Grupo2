package com.example.vamospues.ui.screens.mislobbies

import com.example.vamospues.model.ResumenLobby
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.model.estado.Bloqueado
import com.example.vamospues.model.estado.EstadoLobby
import com.example.vamospues.model.estado.Finalizado
import com.example.vamospues.model.estado.PendienteModeracion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class MisLobbiesRemotoTest {

    @Test
    fun clasificaPorOrganizadorYEstadoDeParticipacionPropio() {
        val state = misLobbiesDesdeResumenes(
            ACTOR,
            listOf(
                resumen("creado", organizadorId = ACTOR, esOrganizador = true, estado = PendienteModeracion()),
                resumen("confirmado", participacion = EstadoParticipacion.CONFIRMADA),
                resumen("pendiente", participacion = EstadoParticipacion.PENDIENTE),
                resumen("cancelado", participacion = EstadoParticipacion.CANCELADA),
                resumen("rechazado", participacion = EstadoParticipacion.RECHAZADA),
                resumen("ajeno", participacion = null),
            ),
        )
        assertEquals(listOf("creado"), state.creados.map { it.id })
        assertEquals(listOf("confirmado", "pendiente", "cancelado", "rechazado"), state.participaciones.map { it.id })
        assertNull(state.creados.single().estadoParticipacion)
    }

    @Test
    fun canceladoYRechazadoVanAlHistorialJuntoAFinalizadoYBloqueado() {
        val state = misLobbiesDesdeResumenes(
            ACTOR,
            listOf(
                resumen("activo", participacion = EstadoParticipacion.CONFIRMADA),
                resumen("cancelado", participacion = EstadoParticipacion.CANCELADA),
                resumen("rechazado", participacion = EstadoParticipacion.RECHAZADA),
                resumen("finalizado", participacion = EstadoParticipacion.CONFIRMADA, estado = Finalizado()),
                resumen("bloqueado", participacion = EstadoParticipacion.CONFIRMADA, estado = Bloqueado()),
            ),
        )
        val (historial, activos) = state.participaciones.partition { it.esHistorial() }
        assertEquals(listOf("activo"), activos.map { it.id })
        assertEquals(listOf("cancelado", "rechazado", "finalizado", "bloqueado"), historial.map { it.id })
        assertEquals(
            listOf("30 ene · Participación cancelada", "30 ene · Solicitud rechazada", "30 ene · Finalizado", "30 ene · Bloqueado"),
            historial.map { it.subtituloHistorial() },
        )
    }

    @Test
    fun noExigeUbicacionNiInventaConteo() {
        val state = misLobbiesDesdeResumenes(
            ACTOR,
            listOf(
                resumen("con-conteo", participacion = EstadoParticipacion.CONFIRMADA, cupo = 5, confirmados = 4),
                resumen("sin-conteo", participacion = EstadoParticipacion.CONFIRMADA, confirmados = null),
            ),
        )
        val (conConteo, sinConteo) = state.participaciones
        assertNull(conConteo.nombreLugar)
        assertEquals("Queda 1 lugar · 4/5", conConteo.cuposTexto())
        assertEquals(1, conConteo.cuposDisponibles())
        assertEquals(TEXTO_CUPOS_NO_DISPONIBLES, sinConteo.cuposTexto())
        assertNull(sinConteo.cuposDisponibles())
        // El check-in propio no viene en get-mis-lobbies: nunca se afirma asistencia.
        assertFalse(conConteo.asistio)
    }

    @Test
    fun sinBanderaDelServidorUsaOrganizadorIdDelActor() {
        val lobbies = listOf(resumen("x", organizadorId = ACTOR, esOrganizador = null))
        assertEquals(listOf("x"), misLobbiesDesdeResumenes(ACTOR, lobbies).creados.map { it.id })
        // Para otro actor el mismo lobby no es propio y, sin participación, no aparece.
        val otro = misLobbiesDesdeResumenes("otro-actor", lobbies)
        assertTrue(otro.creados.isEmpty() && otro.participaciones.isEmpty())
    }

    @Test
    fun eliminaDuplicadosYListaVaciaDaAmbasVacias() {
        val lobby = resumen("dup", participacion = EstadoParticipacion.CONFIRMADA)
        assertEquals(1, misLobbiesDesdeResumenes(ACTOR, listOf(lobby, lobby)).participaciones.size)
        val vacio = misLobbiesDesdeResumenes(ACTOR, emptyList())
        assertTrue(vacio.creados.isEmpty() && vacio.participaciones.isEmpty())
    }

    private fun resumen(
        id: String,
        organizadorId: String = "otro-organizador",
        esOrganizador: Boolean? = false,
        participacion: EstadoParticipacion? = null,
        estado: EstadoLobby = Activo(),
        cupo: Int = 6,
        confirmados: Int? = 2,
    ) = ResumenLobby(
        id = id,
        titulo = "Lobby $id",
        descripcion = "Descripción",
        fechaHora = LocalDateTime.of(2027, 1, 30, 19, 0),
        cupoMaximo = cupo,
        estado = estado,
        organizadorId = organizadorId,
        nivel = NivelHabilidad.AVANZADO,
        categoria = "Ajedrez",
        organizador = "Org",
        participantesConfirmados = confirmados,
        esOrganizador = esOrganizador,
        estadoParticipacion = participacion,
    )

    private companion object {
        const val ACTOR = "usuario-local-prueba-1"
    }
}
