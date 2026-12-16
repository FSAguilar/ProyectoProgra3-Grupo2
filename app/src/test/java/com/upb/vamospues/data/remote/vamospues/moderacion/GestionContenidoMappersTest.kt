package com.upb.vamospues.data.remote.vamospues.moderacion

import com.upb.vamospues.model.enums.EstadoParticipacion
import com.upb.vamospues.model.enums.EstadoReporte
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GestionContenidoMappersTest {
    @Test
    fun perfilMantieneLasEstadisticasYValidaLaIdentidad() {
        val dto = PerfilSolicitanteDto("solicitante", "Persona", 82, 3, 2, "PENDIENTE")
        val perfil = dto.aDominio("solicitante")
        assertEquals(82, perfil.karma)
        assertEquals(3, perfil.organizados)
        assertEquals(2, perfil.completados)
        assertEquals(EstadoParticipacion.PENDIENTE, perfil.solicitud)
        assertThrows(IllegalArgumentException::class.java) { dto.aDominio("otra-persona") }
        assertThrows(IllegalArgumentException::class.java) { dto.copy(completados = -1).aDominio("solicitante") }
    }

    @Test
    fun reporteMantieneLaEvidenciaOpcionalYElEstado() {
        val fecha = "2026-12-01T21:30:00Z"
        val dto = ReporteRemotoDto("reporte", "MENSAJE", "Vóley", "ACOSO", fecha, "RESUELTO",
            "Texto reportado", null, "Revisión completada")
        val reporte = dto.aDominio()
        assertEquals(TipoContenido.MENSAJE, reporte.tipo)
        assertEquals(Instant.parse(fecha), reporte.creadoEn)
        assertEquals(EstadoReporte.RESUELTO, reporte.estado)
        assertEquals("Texto reportado", reporte.evidencia)
        assertEquals("Revisión completada", reporte.motivoResolucion)
        assertThrows(IllegalArgumentException::class.java) { dto.copy(estado = "INEXISTENTE").aDominio() }
    }
}
