package com.upb.vamospues.ui.screens.chat

import androidx.lifecycle.viewModelScope
import com.upb.vamospues.data.chat.AccesoChat
import com.upb.vamospues.data.chat.ChatRepository
import com.upb.vamospues.data.chat.CursorChat
import com.upb.vamospues.data.chat.PaginaChat
import com.upb.vamospues.data.chat.RespuestaChat
import com.upb.vamospues.model.MensajeChat
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.util.Resultado
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    private val identidad = UsuarioAutenticado("uid", "usuario@example.test")
    private val viejo = mensaje("viejo", "2026-12-14T18:00:00Z")
    private val reciente = mensaje("reciente", "2026-12-15T01:30:00Z")
    private val nuevo = mensaje("nuevo", "2026-12-15T06:00:00Z")

    @Test
    fun paginaSinPerderBorradorYDetieneLasConsultasAlOcultarse() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repo = Repo(identidad)
        val vm = ChatViewModel("lobby", repo, { ZoneId.of("America/La_Paz") })
        try {
            repo.leer = { antes, despues ->
                when {
                    antes != null -> pagina(listOf(viejo))
                    despues != null -> pagina(listOf(nuevo))
                    else -> pagina(listOf(reciente), hayMas = true)
                }
            }
            vm.mostrar(true)
            runCurrent()
            assertEquals(1, repo.consultas.size)
            assertTrue(vm.uiState.value.hayAnteriores)
            val inicial = (vm.uiState.value.estado as ChatUiState.Conversacion).mensajes.single()
            assertTrue(inicial.esPropio)
            assertEquals(LocalDate.of(2026, 12, 14), inicial.fecha)
            vm.cambiarBorrador("borrador")
            vm.cargarAnteriores()
            runCurrent()
            assertEquals(reciente.id, repo.consultas[1].first?.id)
            assertFalse(vm.uiState.value.hayAnteriores)
            advanceTimeBy(5_000)
            runCurrent()
            assertEquals(reciente.id, repo.consultas[2].second?.id)
            assertEquals(listOf(viejo.id, reciente.id, nuevo.id),
                (vm.uiState.value.estado as ChatUiState.Conversacion).mensajes.map { it.id })
            assertEquals("borrador", vm.uiState.value.borrador)
            vm.mostrar(false)
            runCurrent()
            advanceTimeBy(60_000)
            runCurrent()
            assertEquals(3, repo.consultas.size)
            vm.mostrar(true)
            runCurrent()
            assertEquals(4, repo.consultas.size)
        } finally {
            vm.viewModelScope.cancel()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun evitaDobleEnvioYReutilizaElIdHastaLaConfirmacion() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repo = Repo(identidad)
        var ids = 0
        val vm = ChatViewModel("lobby", repo, crearId = { "intento-${++ids}" })
        try {
            vm.mostrar(true)
            runCurrent()
            vm.cambiarBorrador(" ")
            vm.enviar()
            runCurrent()
            assertEquals(0, repo.envios.size)
            vm.cambiarBorrador("😀".repeat(2001))
            vm.enviar()
            runCurrent()
            assertEquals(0, repo.envios.size)
            vm.cambiarBorrador("Hola")
            vm.enviar()
            vm.enviar()
            runCurrent()
            assertEquals(listOf("intento-1"), repo.envios)
            assertEquals("Hola", vm.uiState.value.borrador)
            repo.guardar = { Resultado.Exito(RespuestaChat.Datos(nuevo)) }
            vm.enviar()
            runCurrent()
            assertEquals(listOf("intento-1", "intento-1"), repo.envios)
            assertEquals("", vm.uiState.value.borrador)
            assertEquals(1, ids)
            assertTrue(repo.consultas.size >= 2)
        } finally {
            vm.viewModelScope.cancel()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun cambioDeSesionCancelaElHistorialEnCursoYRevocacionVaciaLaVista() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repo = Repo(identidad)
        val vm = ChatViewModel("lobby", repo)
        try {
            var cancelada = false
            repo.leer = { antes, _ ->
                if (antes != null) {
                    try { awaitCancellation() } finally { cancelada = true }
                }
                pagina(listOf(reciente), hayMas = true)
            }
            vm.mostrar(true)
            runCurrent()
            vm.cambiarBorrador("privado")
            vm.cargarAnteriores()
            runCurrent()
            repo.sesion.value = null
            runCurrent()
            assertTrue(cancelada)
            assertEquals(ChatUiState.SinAcceso, vm.uiState.value.estado)
            assertEquals("", vm.uiState.value.borrador)
            repo.leer = { _, _ -> pagina(acceso = AccesoChat.BLOQUEADO) }
            repo.sesion.value = UsuarioAutenticado("otra", "otra@example.test")
            runCurrent()
            assertEquals(ChatUiState.Bloqueado, vm.uiState.value.estado)
            repo.leer = { _, _ -> pagina(acceso = AccesoChat.SOLO_LECTURA) }
            vm.refrescar()
            runCurrent()
            assertEquals(ChatUiState.SoloLectura(emptyList()), vm.uiState.value.estado)
            vm.cambiarBorrador("texto")
            vm.enviar()
            runCurrent()
            assertEquals(emptyList<String>(), repo.envios)
            repo.leer = { _, _ -> Resultado.Exito(RespuestaChat.SinAcceso) }
            vm.refrescar()
            runCurrent()
            assertEquals(ChatUiState.SinAcceso, vm.uiState.value.estado)
            val ultimaCuenta = repo.consultas.size
            advanceTimeBy(60_000)
            runCurrent()
            assertEquals(ultimaCuenta, repo.consultas.size)
        } finally {
            vm.viewModelScope.cancel()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun conservaHistorialTrasLaBajaYActivaElEnvioCuandoVuelveUnConfirmado() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repo = Repo(identidad)
        val vm = ChatViewModel("lobby", repo)
        try {
            repo.leer = { _, _ -> pagina(acceso = AccesoChat.BLOQUEADO, confirmados = 0) }
            vm.mostrar(true)
            runCurrent()
            assertEquals(ChatUiState.Bloqueado, vm.uiState.value.estado)

            repo.leer = { _, _ -> pagina(listOf(reciente), organizadorId = identidad.uid) }
            vm.refrescar()
            runCurrent()
            val mensaje = (vm.uiState.value.estado as ChatUiState.Conversacion).mensajes.single()
            assertTrue(mensaje.organizador)
            assertEquals(identidad.uid, mensaje.autorId)
            vm.cambiarBorrador("En espera")

            repo.leer = { _, _ -> pagina(acceso = AccesoChat.SOLO_LECTURA, confirmados = 0) }
            vm.refrescar()
            runCurrent()
            val historial = vm.uiState.value.estado as ChatUiState.SoloLectura
            assertEquals(listOf(reciente.id), historial.mensajes.map { it.id })
            vm.enviar()
            runCurrent()
            assertTrue(repo.envios.isEmpty())
            assertEquals("En espera", vm.uiState.value.borrador)
        } finally {
            vm.viewModelScope.cancel()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun agrupaPorIdentificadorDiaYProximidad() {
        val fecha = LocalDate.of(2026, 12, 15)
        val base = MensajeChatUi("1", "Nombre", "Hola", java.time.LocalTime.NOON, false, fecha, "uid")
        assertFalse(iniciaGrupoChat(base, base.copy(id = "2", autor = "Otro nombre", hora = base.hora.plusMinutes(2))))
        assertTrue(iniciaGrupoChat(base, base.copy(autorId = "otro")))
        assertTrue(iniciaGrupoChat(base, base.copy(fecha = fecha.plusDays(1))))
        assertTrue(iniciaGrupoChat(base, base.copy(hora = base.hora.plusMinutes(6))))
        assertEquals(indiceColorAutor(base.autorId, 7), indiceColorAutor(base.copy(autor = "Otro").autorId, 7))
    }

    private fun mensaje(id: String, fecha: String) =
        MensajeChat(id, "lobby", identidad.uid, "Persona", "Texto", Instant.parse(fecha))

    private class Repo(identidad: UsuarioAutenticado) : ChatRepository {
        val sesion = MutableStateFlow<UsuarioAutenticado?>(identidad)
        private val avisos = MutableSharedFlow<String>(extraBufferCapacity = 1)
        val consultas = mutableListOf<Pair<CursorChat?, CursorChat?>>()
        val envios = mutableListOf<String>()
        var leer: suspend (CursorChat?, CursorChat?) -> Resultado<RespuestaChat<PaginaChat>> =
            { _, _ -> pagina() }
        var guardar: suspend () -> Resultado<RespuestaChat<MensajeChat>> = { Resultado.Error("Sin conexión") }

        override fun observarSesion() = sesion
        override fun observarInvalidaciones(lobbyId: String) = avisos.filter { it == lobbyId }.map { }
        override fun invalidar(lobbyId: String) { avisos.tryEmit(lobbyId) }
        override suspend fun obtener(
            sesion: UsuarioAutenticado, lobbyId: String, antes: CursorChat?, despues: CursorChat?,
        ): Resultado<RespuestaChat<PaginaChat>> {
            assertEquals("lobby", lobbyId)
            consultas.add(antes to despues)
            return leer(antes, despues)
        }

        override suspend fun enviar(
            sesion: UsuarioAutenticado, lobbyId: String, mensajeId: String, texto: String,
        ): Resultado<RespuestaChat<MensajeChat>> {
            assertEquals("lobby", lobbyId)
            envios.add(mensajeId)
            return guardar()
        }
    }

    companion object {
        private fun pagina(
            mensajes: List<MensajeChat> = emptyList(),
            hayMas: Boolean = false,
            acceso: AccesoChat = AccesoChat.ACTIVO,
            confirmados: Int = 1,
            organizadorId: String? = null,
        ) = Resultado.Exito(RespuestaChat.Datos(PaginaChat(
            acceso, "Evento", confirmados, 1, confirmados == 0, mensajes,
            mensajes.firstOrNull()?.let { CursorChat(it.fechaHora, it.id) },
            mensajes.lastOrNull()?.let { CursorChat(it.fechaHora, it.id) }, hayMas,
            organizadorId = organizadorId,
        )))
    }
}
