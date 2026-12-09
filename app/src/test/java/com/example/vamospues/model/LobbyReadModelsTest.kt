package com.example.vamospues.model

import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.model.estado.Activo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime

class LobbyReadModelsTest {
    private val resumen = ResumenLobby(
        id = "lobby-prueba",
        titulo = "Encuentro",
        descripcion = "Descripción",
        fechaHora = LocalDateTime.of(2027, 1, 30, 15, 0),
        cupoMaximo = 5,
        estado = Activo(),
    )

    @Test
    fun conservaDiferenciaEntreConteoAusenteYCero() {
        assertNull(resumen.cuposDisponibles())
        assertEquals(5, resumen.copy(participantesConfirmados = 0).cuposDisponibles())
        assertEquals(0, resumen.copy(participantesConfirmados = 5).cuposDisponibles())
    }

    @Test
    fun elConteoRemotoIncluyeParticipantesFueraDeLaListaVisible() {
        val participante = ParticipanteVisible(
            lobbyId = resumen.id,
            usuarioId = "usuario-prueba",
            fechaUnion = Instant.parse("2026-12-09T01:04:42.518Z"),
            estado = EstadoParticipacion.CONFIRMADA,
            checkInRealizado = false,
        )
        val detalleBase = DetalleLobbyRemoto(resumen.copy(participantesConfirmados = 3))
        val detalle = detalleBase.copy(participantesVisibles = listOf(participante))

        assertNull(detalleBase.participantesVisibles)
        assertEquals(emptyList<ParticipanteVisible>(), detalleBase.copy(participantesVisibles = emptyList()).participantesVisibles)
        assertEquals(1, detalle.participantesVisibles?.size)
        assertEquals(2, detalle.resumen.cuposDisponibles())
    }
}
