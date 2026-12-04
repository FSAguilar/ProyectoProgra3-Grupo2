package com.example.vamospues.ui.screens.detalle

import com.example.vamospues.model.Categoria
import com.example.vamospues.model.Lobby
import com.example.vamospues.model.Usuario
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.ZoneId

class ConsultaClimaTest {
    private val fecha = LocalDateTime.of(2026, 12, 5, 19, 30)

    @Test
    fun seConstruyeDesdeElLobbyPersistidoSinUsarElResumen() {
        val consulta = ConsultaClima.desde(lobby(Visibilidad.PUBLICO))
        assertEquals(-16.4956, consulta.latitud, 0.0)
        assertEquals(-68.1336, consulta.longitud, 0.0)
        assertEquals(fecha, consulta.fechaHoraLocalPronostico)
        assertTrue(consulta.esPublica)
    }

    @Test
    fun lobbyPrivadoQuedaMarcadoParaNoEnviarCoordenadas() {
        assertFalse(ConsultaClima.desde(lobby(Visibilidad.PRIVADO)).esPublica)
    }

    @Test
    fun convierteLaHoraDelEventoALaZonaDelPronostico() {
        val consulta = ConsultaClima.desde(lobby(Visibilidad.PUBLICO), zona = ZoneOffset.UTC)
        assertEquals(fecha.minusHours(4), consulta.fechaHoraLocalPronostico)
    }

    @Test
    fun usaLaZonaDelLobbyCuandoNoSeEspecificaOtra() {
        val consulta = ConsultaClima.desde(lobby(Visibilidad.PUBLICO, ZoneOffset.UTC))
        assertEquals(fecha.minusHours(4), consulta.fechaHoraLocalPronostico)
    }

    private fun lobby(visibilidad: Visibilidad, zona: ZoneId = ZoneId.of("America/La_Paz")) = Lobby(
        id = "lobby-prueba",
        titulo = "Partido",
        descripcion = "Prueba",
        fechaHora = fecha,
        cupoMaximo = 10,
        tipoAcceso = TipoAcceso.AUTOMATICO,
        visibilidad = visibilidad,
        codigoInvitacion = "",
        categoria = Categoria("futbol", "Fútbol", false),
        latitud = -16.4956,
        longitud = -68.1336,
        nombreLugar = "Plaza Murillo",
        direccion = "La Paz",
        referencia = "",
        nivel = NivelHabilidad.PRINCIPIANTE,
        organizador = Usuario("u1", "Organizador", "org@example.com"),
        zona = zona,
    )
}
