package com.example.vamospues.ui.screens.explorar

import com.example.vamospues.model.Categoria
import com.example.vamospues.model.ResumenLobby
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.model.estado.EstadoLobby
import com.example.vamospues.model.estado.Lleno
import com.example.vamospues.model.estado.PendienteModeracion
import com.example.vamospues.util.Resultado
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ExplorarRemotoTest {
    private val hoy = LocalDate.of(2027, 1, 30)
    private val categorias = Resultado.Exito(listOf(Categoria("c1", "Fútbol", false), Categoria("c2", "Juegos de mesa", false)))
    // Plaza Murillo, La Paz.
    private val origen = Ubicacion(-16.4955, -68.1336, "Origen", "", "")

    private fun estado(
        lobbies: List<ResumenLobby>,
        categoria: String? = null,
        radioKm: Int = RADIO_DEFECTO_KM,
        origen: Ubicacion? = null,
        resultadoCategorias: Resultado<List<Categoria>> = categorias,
    ) = construirEstadoExplorarRemoto(Resultado.Exito(lobbies), resultadoCategorias, categoria, radioKm, origen, hoy)

    @Test
    fun cuposSalenDelConteoRemotoNoDeParticipacionesLocales() {
        val state = estado(listOf(resumen(cupo = 10, confirmados = 7))) as ExplorarUiState.Contenido
        val item = state.lobbies.single()
        assertEquals(3, item.cuposDisponibles)
        assertEquals(10, item.cupoMaximo)
        assertEquals("Fútbol", item.categoriaNombre)
        assertEquals("Principiante", item.nivelTexto)
        assertEquals(hoy, state.fechaReferencia)
    }

    @Test
    fun soloMuestraPublicosActivos() {
        val state = estado(
            listOf(
                resumen(id = "ok"),
                resumen(id = "privado", visibilidad = Visibilidad.PRIVADO),
                resumen(id = "pendiente", estado = PendienteModeracion()),
                resumen(id = "lleno", estado = Lleno(), confirmados = 10),
                resumen(id = "sin-visibilidad", visibilidad = null),
            ),
        ) as ExplorarUiState.Contenido
        assertEquals(listOf("ok"), state.lobbies.map { it.id })
    }

    @Test
    fun conteoAusenteEsErrorDeContratoNoCero() {
        val state = estado(listOf(resumen(confirmados = null)))
        assertTrue(state is ExplorarUiState.Error)
        assertEquals(MENSAJE_EXPLORAR_DATOS_INCOMPLETOS, (state as ExplorarUiState.Error).mensaje)
    }

    @Test
    fun ubicacionAusenteNoSeInventaNiSeFiltraPorRadio() {
        val state = estado(
            listOf(resumen(latitud = null, longitud = null, nombreLugar = null)),
            radioKm = 2,
            origen = origen,
        ) as ExplorarUiState.Contenido
        val item = state.lobbies.single()
        assertEquals(TEXTO_UBICACION_NO_DISPONIBLE, item.nombreLugar)
        assertNull(item.distanciaMetros)
        assertEquals(TEXTO_DISTANCIA_NO_DISPONIBLE, item.distanciaTexto)
    }

    @Test
    fun filtroDeRadioUsaCoordenadasRealesSoloConOrigen() {
        val cerca = resumen(id = "cerca", latitud = -16.5000, longitud = -68.1300) // ~0,6 km
        val lejos = resumen(id = "lejos", latitud = -16.5500, longitud = -68.0700) // ~9 km
        val conOrigen = estado(listOf(cerca, lejos), radioKm = 2, origen = origen) as ExplorarUiState.Contenido
        assertEquals(listOf("cerca"), conOrigen.lobbies.map { it.id })
        assertTrue(conOrigen.tieneOrigenUbicacion)
        assertTrue(conOrigen.lobbies.single().distanciaTexto.endsWith(" m"))

        val sinOrigen = estado(listOf(cerca, lejos), radioKm = 2) as ExplorarUiState.Contenido
        assertEquals(listOf("cerca", "lejos"), sinOrigen.lobbies.map { it.id })
        assertTrue(sinOrigen.lobbies.all { it.distanciaMetros == null })
    }

    @Test
    fun filtroPorCategoriaConservaAliasDeJuegos() {
        val lobbies = listOf(resumen(id = "f", categoria = "Fútbol"), resumen(id = "j", categoria = "Juegos de mesa"))
        val juegos = estado(lobbies, categoria = "Juegos") as ExplorarUiState.Contenido
        assertEquals(listOf("j"), juegos.lobbies.map { it.id })
        assertEquals(listOf("Fútbol", "Juegos"), juegos.categorias)

        val sinCoincidencia = estado(lobbies, categoria = "Cine")
        assertTrue(sinCoincidencia is ExplorarUiState.SinResultados)
    }

    @Test
    fun errorDelRepositorioSeConservaYCategoriasCaenAlDefecto() {
        val error = construirEstadoExplorarRemoto(
            Resultado.Error("No se pudo conectar con VamosPues."), categorias, "Fútbol", 5, null, hoy,
        )
        assertEquals(ExplorarUiState.Error("No se pudo conectar con VamosPues.", "Fútbol", 5), error)

        val vacio = estado(emptyList(), resultadoCategorias = Resultado.Error("x")) as ExplorarUiState.SinResultados
        assertEquals(CATEGORIAS_EXPLORAR_DEFECTO, vacio.categorias)
    }

    private fun resumen(
        id: String = "lobby-1",
        cupo: Int = 10,
        confirmados: Int? = 0,
        estado: EstadoLobby = Activo(),
        visibilidad: Visibilidad? = Visibilidad.PUBLICO,
        categoria: String? = "Fútbol",
        latitud: Double? = -16.5,
        longitud: Double? = -68.13,
        nombreLugar: String? = "Cancha",
    ) = ResumenLobby(
        id = id,
        titulo = "Lobby $id",
        descripcion = "Descripción",
        fechaHora = LocalDateTime.of(2027, 1, 30, 19, 0),
        cupoMaximo = cupo,
        estado = estado,
        visibilidad = visibilidad,
        nivel = NivelHabilidad.PRINCIPIANTE,
        categoria = categoria,
        latitud = latitud,
        longitud = longitud,
        nombreLugar = nombreLugar,
        participantesConfirmados = confirmados,
    )
}
