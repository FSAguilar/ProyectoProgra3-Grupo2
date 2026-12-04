package com.example.vamospues.data.local.lobby

import com.example.vamospues.model.Categoria
import com.example.vamospues.model.Usuario
import com.example.vamospues.model.enums.EstadoCuenta
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.model.estado.Bloqueado
import com.example.vamospues.model.estado.EnProceso
import com.example.vamospues.model.estado.Finalizado
import com.example.vamospues.model.estado.Lleno
import com.example.vamospues.model.estado.PendienteModeracion
import com.example.vamospues.data.mappers.*
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LobbyMappersTest {

    @Test
    fun `codigos de estado y enums hacen round trip sin ordinales`() {
        val estadosLobby = listOf(
            PendienteModeracion(),
            Activo(),
            Lleno(),
            EnProceso(),
            Finalizado(),
            Bloqueado(),
        )
        for (estado in estadosLobby) {
            val restaurado = codigoAEstadoLobby(estado.aCodigo())
            assertEquals(estado::class, restaurado::class)
        }

        EstadoCuenta.entries.forEach { assertEquals(it, codigoAEstadoCuenta(it.aCodigo())) }
        EstadoParticipacion.entries.forEach { assertEquals(it, codigoAEstadoParticipacion(it.aCodigo())) }
        TipoAcceso.entries.forEach { assertEquals(it, codigoATipoAcceso(it.aCodigo())) }
        Visibilidad.entries.forEach { assertEquals(it, codigoAVisibilidad(it.aCodigo())) }
        NivelHabilidad.entries.forEach { assertEquals(it, codigoANivelHabilidad(it.aCodigo())) }
    }

    @Test
    fun `realizarCheckIn compara por id entre instancias distintas de Usuario`() {
        val categoria = Categoria("futbol", "Fútbol", requiereVerificacionEdad = false)
        val organizador = Usuario("org-1", "Lucía", "lucia@example.com")
        val participanteOriginal = Usuario("usr-1", "Diego", "diego@example.com")
        val participanteRehidratado = Usuario("usr-1", "Diego", "diego@example.com")

        val lobby = organizador.crearLobby(
            id = "lobby-checkin",
            titulo = "Partido",
            descripcion = "Desc",
            fechaHora = LocalDateTime.of(2026, 12, 20, 18, 0),
            cupoMaximo = 4,
            tipoAcceso = TipoAcceso.AUTOMATICO,
            visibilidad = Visibilidad.PUBLICO,
            categoria = categoria,
            latitud = -16.5,
            longitud = -68.13,
            nombreLugar = "Cancha",
            direccion = "Av. 1",
            referencia = "Puerta",
            nivel = NivelHabilidad.PRINCIPIANTE,
        )
        lobby.cambiarEstado(Activo())
        val participacion = participanteOriginal.unirseALobby(lobby)
        assertFalse(participacion.checkInRealizado)

        participanteRehidratado.realizarCheckIn(lobby)

        assertTrue(participacion.checkInRealizado)
    }

    @Test
    fun `rehidratacion restaura estados terminales, checkIn y referencias canonicas sin efectos secundarios`() {
        val orgEntity = UsuarioEntity("org-1", "Lucía", "lucia@example.com", 50, "ACTIVA")
        val user1Entity = UsuarioEntity("usr-1", "Diego", "diego@example.com", 10, "ACTIVA")
        val user2Entity = UsuarioEntity("usr-2", "Ana", "ana@example.com", 20, "ACTIVA")
        val catEntity = CategoriaEntity("futbol", "Fútbol", false)

        val lobbyFinalizado = LobbyEntity(
            id = "lobby-fin",
            organizadorId = "org-1",
            categoriaId = "futbol",
            titulo = "Finalizado",
            descripcion = "Ya terminó",
            fechaHora = "2026-12-10T16:00:00",
            zonaId = "America/La_Paz",
            cupoMaximo = 2,
            tipoAcceso = "CON_APROBACION",
            visibilidad = "PRIVADO",
            codigoInvitacion = "VP-999999",
            nivel = "AVANZADO",
            estado = "FINALIZADO",
            latitud = -16.50,
            longitud = -68.13,
            nombreLugar = "Cancha A",
            direccion = "Dir A",
            referencia = "Ref A",
        )

        val lobbyBloqueado = lobbyFinalizado.copy(
            id = "lobby-bloq",
            titulo = "Bloqueado",
            estado = "BLOQUEADO",
            organizadorId = "usr-1",
        )

        val relFinalizado = LobbyConRelaciones(
            lobby = lobbyFinalizado,
            organizador = orgEntity,
            categoria = catEntity,
            participaciones = listOf(
                ParticipacionConUsuario(
                    participacion = ParticipacionEntity(
                        lobbyId = "lobby-fin",
                        usuarioId = "usr-1",
                        fechaUnion = "2026-12-09T20:00:00Z",
                        estado = "CONFIRMADA",
                        checkInRealizado = true,
                    ),
                    usuario = user1Entity,
                ),
                ParticipacionConUsuario(
                    participacion = ParticipacionEntity(
                        lobbyId = "lobby-fin",
                        usuarioId = "usr-2",
                        fechaUnion = "2026-12-09T21:00:00Z",
                        estado = "RECHAZADA",
                        checkInRealizado = false,
                    ),
                    usuario = user2Entity,
                ),
            ),
        )

        val relBloqueado = LobbyConRelaciones(
            lobby = lobbyBloqueado,
            organizador = user1Entity,
            categoria = catEntity,
            participaciones = emptyList(),
        )

        // Vista para participante usr-1 (no es organizador de lobby-fin, sí de lobby-bloq)
        val rehidratados = LobbyRehidratacionFactory.rehidratarSnapshot(
            relaciones = listOf(relFinalizado, relBloqueado),
            actorId = "usr-1",
        )

        val fin = rehidratados[0]
        val bloq = rehidratados[1]

        assertTrue(fin.estadoActual is Finalizado)
        assertTrue(bloq.estadoActual is Bloqueado)
        assertEquals(1, fin.cuposDisponibles()) // 2 cupos - 1 CONFIRMADA (RECHAZADA no consume)
        assertEquals("", fin.codigoInvitacion) // No se expone al no organizador
        assertEquals("VP-999999", bloq.codigoInvitacion) // Sí se expone al organizador

        val p1 = fin.participaciones.first { it.participante.id == "usr-1" }
        assertTrue(p1.checkInRealizado)
        assertEquals(EstadoParticipacion.CONFIRMADA, p1.estado)
        assertEquals(LocalDateTime.of(2026, 12, 9, 16, 0), p1.fechaUnion) // UTC 20:00 -> La Paz 16:00

        // Misma instancia canónica de usr-1 entre participación en fin y organizador en bloq
        assertSame(p1.participante, bloq.organizador)
        assertSame(p1, p1.participante.participaciones.single())
        assertSame(fin, fin.organizador.crea.single())
        assertSame(bloq, bloq.organizador.crea.single())
    }

    @Test(expected = IllegalStateException::class)
    fun `rehidratacion rechaza estado Lleno con cupos sin confirmar`() {
        val org = UsuarioEntity("org-1", "Lucía", "lucia@example.com", 0, "ACTIVA")
        val cat = CategoriaEntity("futbol", "Fútbol", false)
        val lobbyLlenoSinCupos = LobbyEntity(
            id = "lobby-invalido",
            organizadorId = "org-1",
            categoriaId = "futbol",
            titulo = "Inválido",
            descripcion = "Desc",
            fechaHora = "2026-12-10T16:00:00",
            zonaId = "America/La_Paz",
            cupoMaximo = 2,
            tipoAcceso = "AUTOMATICO",
            visibilidad = "PUBLICO",
            codigoInvitacion = "",
            nivel = "PRINCIPIANTE",
            estado = "LLENO",
            latitud = -16.5,
            longitud = -68.13,
            nombreLugar = "Lugar",
            direccion = "Dir",
            referencia = "Ref",
        )

        LobbyRehidratacionFactory.rehidratarLobby(
            LobbyConRelaciones(lobbyLlenoSinCupos, org, cat, emptyList()),
        )
    }
}
