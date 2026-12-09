package com.example.vamospues.data.remote.vamospues.lobbies.read

import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.data.remote.vamospues.categorias.CategoriasApiService
import com.example.vamospues.data.remote.vamospues.categorias.CategoriasRemoteDataSource
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.ResumenLobby
import com.example.vamospues.model.enums.EstadoParticipacion
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.model.estado.Lleno
import com.example.vamospues.model.estado.PendienteModeracion
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okhttp3.mockwebserver.SocketPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class LobbyLecturasRemotasTest {
    @get:Rule
    val server = MockWebServer()

    private val retrofit by lazy { RetrofitClient.crearVamosPues(server.url("/v2/")) { TOKEN } }
    private val lecturas by lazy {
        LobbyLecturasRemotas(
            CategoriasRemoteDataSource(retrofit.create(CategoriasApiService::class.java)),
            LobbiesLecturaRemoteDataSource(retrofit.create(LobbiesLecturaApiService::class.java)),
        )
    }

    // ---------- Rutas, parámetros y cabeceras ----------

    @Test
    fun lasSeisConsultasUsanRutasYParametrosExactos() = runBlocking {
        repeat(6) { server.enqueue(ok("[]")) }
        server.enqueue(ok(detalleJson(id = "id &?")))

        lecturas.listarLobbies()
        lecturas.listarPorCategoria("cat &?")
        lecturas.listarDetalleAdministrativo()
        lecturas.listarPublicosActivos()
        lecturas.listarMisLobbies("usr &?")
        lecturas.listarCategorias()
        lecturas.obtenerLobby("id &?", "usr &?")

        comprobarGet(server.takeRequest(), "/v2/functions/get-lobbies")
        comprobarGet(server.takeRequest(), "/v2/functions/get-lobbies-categoria", "categoriaId" to "cat &?")
        comprobarGet(server.takeRequest(), "/v2/functions/get-lobbies-detalle")
        comprobarGet(server.takeRequest(), "/v2/functions/get-lobbies-publicos-activos")
        comprobarGet(server.takeRequest(), "/v2/functions/get-mis-lobbies", "usuarioId" to "usr &?")
        comprobarGet(server.takeRequest(), "/v2/functions/get-categorias")
        comprobarGet(server.takeRequest(), "/v2/functions/get-lobby", "id" to "id &?", "usuarioId" to "usr &?")
    }

    @Test
    fun listaVaciaEsExitoYNoError() = runBlocking {
        server.enqueue(ok("[]"))
        assertEquals(emptyList<ResumenLobby>(), exito(lecturas.listarPublicosActivos()))
    }

    // ---------- Categorías ----------

    @Test
    fun categoriasMapeanBandera01ABoolean() = runBlocking {
        server.enqueue(ok("""[${categoriaJson("c1", 0)},${categoriaJson("c2", 1)}]"""))
        val categorias = exito(lecturas.listarCategorias())
        assertEquals(listOf("c1", "c2"), categorias.map { it.id })
        assertEquals(listOf(false, true), categorias.map { it.requiereVerificacionEdad })
    }

    @Test
    fun banderaDistintaDe01OAusenteEsErrorDeContrato() = runBlocking {
        server.enqueue(ok("[${categoriaJson("c1", 2)}]"))
        server.enqueue(ok("""[{"id":"c1","nombre":"Sin bandera"}]"""))
        server.enqueue(ok("[null]"))
        repeat(3) { assertContrato(lecturas.listarCategorias()) }
    }

    @Test
    fun obtenerCategoriaValidaIdY404EsErrorDeNegocio() = runBlocking {
        server.enqueue(ok(categoriaJson("otra", 0)))
        assertContrato(lecturas.obtenerCategoria("c1"))

        server.enqueue(negocio(404, "CATEGORY_NOT_FOUND", "Categoria inexistente"))
        val fallo = lecturas.obtenerCategoria("c1") as ApiCallResult.Failure
        assertEquals(ApiFailureKind.BUSINESS, fallo.kind)
        assertEquals(404, fallo.httpStatus)
        assertEquals("CATEGORY_NOT_FOUND", fallo.data?.code)
        assertEquals("Categoria inexistente", fallo.mensajeLectura("cargar la categoría"))
    }

    // ---------- Públicos activos (Explorar) ----------

    @Test
    fun publicosActivosMapeaUbicacionBasicaYConteoRemoto() = runBlocking {
        server.enqueue(ok("[${publicoJson(cupo = 10, confirmados = 3)}]"))
        val lobby = exito(lecturas.listarPublicosActivos()).single()

        assertEquals("lobby-1", lobby.id)
        assertEquals(LocalDateTime.of(2027, 1, 30, 15, 0), lobby.fechaHora)
        assertEquals(ZoneId.of("America/La_Paz"), lobby.zona)
        assertTrue(lobby.estado is Activo)
        assertEquals(TipoAcceso.AUTOMATICO, lobby.tipoAcceso)
        assertEquals(Visibilidad.PUBLICO, lobby.visibilidad)
        assertEquals(NivelHabilidad.PRINCIPIANTE, lobby.nivel)
        assertEquals("Ajedrez", lobby.categoria)
        assertEquals("Organizador de prueba", lobby.organizador)
        assertEquals(-16.5, lobby.latitud!!, 0.0)
        assertEquals(-68.13, lobby.longitud!!, 0.0)
        assertEquals("Lugar ficticio", lobby.nombreLugar)
        assertEquals(3, lobby.participantesConfirmados)
        assertEquals(7, lobby.cuposDisponibles())
        // La proyección pública no tiene relación con el actor.
        assertNull(lobby.esOrganizador)
        assertNull(lobby.estadoParticipacion)
    }

    @Test
    fun cupoLlenoYCeroConfirmadosSonConteosConocidos() = runBlocking {
        server.enqueue(ok("[${publicoJson(id = "a", cupo = 4, confirmados = 4, estado = "LLENO")},${publicoJson(id = "b", cupo = 4, confirmados = 0)}]"))
        val (lleno, vacio) = exito(lecturas.listarPublicosActivos())
        assertTrue(lleno.estado is Lleno)
        assertEquals(0, lleno.cuposDisponibles())
        assertEquals(4, vacio.cuposDisponibles())
    }

    @Test
    fun proyeccionPublicaIncompletaOInvalidaEsErrorDeContrato() = runBlocking {
        val invalidos = listOf(
            publicoJson(confirmados = null),
            publicoJson(cupo = 2, confirmados = 3),
            publicoJson(confirmados = -1),
            publicoJson(cupo = 0, confirmados = 0),
            publicoJson().replace("\"nombreLugar\":\"Lugar ficticio\",", ""),
            publicoJson().replace("\"latitud\":-16.5,", ""),
            publicoJson().replace("-16.5", "95.0"),
            publicoJson(estado = "ACTIVA"),
            publicoJson().replace("2027-01-30T15:00:00", "30/01/2027 15:00"),
            publicoJson().replace("America/La_Paz", "Zona/Inexistente"),
        )
        invalidos.forEach { server.enqueue(ok("[$it]")) }
        invalidos.forEach { _ -> assertContrato(lecturas.listarPublicosActivos()) }
    }

    // ---------- Mis lobbies ----------

    @Test
    fun misLobbiesConservaRolYEstadoDeParticipacionPropia() = runBlocking {
        server.enqueue(
            ok(
                "[" + listOf(
                    misLobbyJson("creado", organizadorId = ACTOR, esOrganizador = 1, estadoParticipacion = null),
                    misLobbyJson("confirmado", estadoParticipacion = "CONFIRMADA"),
                    misLobbyJson("cancelado", estadoParticipacion = "CANCELADA"),
                    misLobbyJson("rechazado", estadoParticipacion = "RECHAZADA", estado = "PENDIENTE_MODERACION"),
                ).joinToString(",") + "]",
            ),
        )
        val lista = exito(lecturas.listarMisLobbies(ACTOR))

        assertEquals(listOf(true, false, false, false), lista.map { it.esOrganizador })
        assertEquals(
            listOf(null, EstadoParticipacion.CONFIRMADA, EstadoParticipacion.CANCELADA, EstadoParticipacion.RECHAZADA),
            lista.map { it.estadoParticipacion },
        )
        assertTrue(lista[3].estado is PendienteModeracion)
        // get-mis-lobbies no trae ubicación: queda ausente, no (0,0).
        assertTrue(lista.all { it.latitud == null && it.longitud == null && it.nombreLugar == null })
        assertEquals(listOf(2, 2, 2, 2), lista.map { it.participantesConfirmados })
    }

    @Test
    fun misLobbiesRechazaFilasInconsistentesConElActor() = runBlocking {
        val invalidos = listOf(
            misLobbyJson("x", organizadorId = "otro", esOrganizador = 1),
            misLobbyJson("x", organizadorId = ACTOR, esOrganizador = 0, estadoParticipacion = "CONFIRMADA"),
            misLobbyJson("x", esOrganizador = 0, estadoParticipacion = null),
            misLobbyJson("x", esOrganizador = 2),
            misLobbyJson("x", estadoParticipacion = "ACTIVA"),
        )
        invalidos.forEach { server.enqueue(ok("[$it]")) }
        invalidos.forEach { _ -> assertContrato(lecturas.listarMisLobbies(ACTOR)) }
    }

    @Test
    fun misLobbiesUsuarioInexistenteEsErrorNoListaVacia() = runBlocking {
        server.enqueue(negocio(404, "USER_NOT_FOUND", "Usuario inexistente"))
        val resultado = lecturas.listarMisLobbies(ACTOR)
        assertFalse(resultado.esLobbyNoEncontrado())
        assertTrue(resultado.aResultadoLectura("cargar tus lobbies") is Resultado.Error)
    }

    // ---------- Detalle (get-lobby) ----------

    @Test
    fun detalleMapeaProyeccionCompletaSinParticipantesNiCodigo() = runBlocking {
        server.enqueue(ok(detalleJson(organizadorId = ACTOR, confirmados = 1)))
        val detalle = exito(lecturas.obtenerLobby("lobby-1", ACTOR))

        assertEquals("Av. Siempre Viva", detalle.direccion)
        assertEquals("", detalle.referencia)
        assertNull(detalle.participantesVisibles)
        assertEquals(true, detalle.resumen.esOrganizador)
        assertEquals(1, detalle.resumen.participantesConfirmados)
        assertEquals(4, detalle.resumen.cuposDisponibles())
        assertEquals("Lugar ficticio", detalle.resumen.nombreLugar)

        server.enqueue(ok(detalleJson(organizadorId = "otro")))
        assertEquals(false, exito(lecturas.obtenerLobby("lobby-1", ACTOR)).resumen.esOrganizador)
    }

    @Test
    fun detalleDeOtroIdEsErrorDeContrato() = runBlocking {
        server.enqueue(ok(detalleJson(id = "otro")))
        assertContrato(lecturas.obtenerLobby("lobby-1", ACTOR))
    }

    @Test
    fun soloLobbyNotFoundDeNegocioEsAusencia() = runBlocking {
        server.enqueue(negocio(404, "LOBBY_NOT_FOUND", "Lobby no disponible"))
        val ausente = lecturas.obtenerLobby("lobby-1", ACTOR)
        assertTrue(ausente.esLobbyNoEncontrado())
        assertEquals(Resultado.Exito(null), ausente.aResultadoDetalle())

        server.enqueue(negocio(404, "USER_NOT_FOUND", "Usuario inexistente"))
        server.enqueue(MockResponse().setResponseCode(404).setBody("not found"))
        server.enqueue(negocio(403, "FORBIDDEN", "Prohibido"))
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
        repeat(4) {
            val resultado = lecturas.obtenerLobby("lobby-1", ACTOR)
            assertFalse(resultado.esLobbyNoEncontrado())
            assertTrue(resultado.aResultadoDetalle() is Resultado.Error)
        }
    }

    @Test
    fun detalleConvertidoAResultadoConservaDatos() = runBlocking {
        server.enqueue(ok(detalleJson()))
        val resultado = lecturas.obtenerLobby("lobby-1", ACTOR).aResultadoDetalle()
        assertEquals("lobby-1", ((resultado as Resultado.Exito<DetalleLobbyRemoto?>).datos)?.resumen?.id)
    }

    // ---------- Por categoría y administrativos ----------

    @Test
    fun porCategoriaMapeaConteoYRechazaOtraCategoria() = runBlocking {
        server.enqueue(ok("[${lobbyCategoriaJson("cat-1")}]"))
        val lobby = exito(lecturas.listarPorCategoria("cat-1")).single()
        assertEquals("cat-1", lobby.categoriaId)
        assertEquals(1, lobby.participantesConfirmados)
        assertNull(lobby.organizadorId)
        assertNull(lobby.latitud)

        server.enqueue(ok("[${lobbyCategoriaJson("cat-2")}]"))
        assertContrato(lecturas.listarPorCategoria("cat-1"))

        server.enqueue(negocio(404, "CATEGORY_NOT_FOUND", "Categoria inexistente"))
        assertEquals(ApiFailureKind.BUSINESS, (lecturas.listarPorCategoria("cat-9") as ApiCallResult.Failure).kind)
    }

    @Test
    fun administrativosNoInventanConteoNiUbicacion() = runBlocking {
        server.enqueue(ok("[${lobbyAdminJson()}]"))
        val lobby = exito(lecturas.listarLobbies()).single()
        assertTrue(lobby.estado is PendienteModeracion)
        assertEquals("usuario-crud", lobby.organizadorId)
        assertNull(lobby.participantesConfirmados)
        assertNull(lobby.cuposDisponibles())
        assertNull(lobby.latitud)

        server.enqueue(
            ok("""[{"id":"l","titulo":"T","descripcion":"D","fechaHora":"2027-01-30T15:00:00","cupoMaximo":1,"estado":"PENDIENTE_MODERACION","categoria":"Ajedrez","organizador":"Org"}]"""),
        )
        val reducido = exito(lecturas.listarDetalleAdministrativo()).single()
        assertEquals("Ajedrez", reducido.categoria)
        assertEquals("Org", reducido.organizador)
        assertNull(reducido.categoriaId)
        assertNull(reducido.organizadorId)
        assertNull(reducido.participantesConfirmados)
    }

    // ---------- Errores de transporte y envelope ----------

    @Test
    fun erroresDeTransporteSePropaganTipados() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(500).setBody("<html>error</html>"))
        server.enqueue(MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AFTER_REQUEST))
        server.enqueue(MockResponse().setResponseCode(200).setHeader("Content-Type", "application/json").setBody("{no json"))

        assertEquals(ApiFailureKind.GATEWAY, (lecturas.listarPublicosActivos() as ApiCallResult.Failure).kind)
        val io = lecturas.listarPublicosActivos() as ApiCallResult.Failure
        assertEquals(ApiFailureKind.IO, io.kind)
        assertEquals("No se pudo conectar con VamosPues.", io.mensajeLectura("cargar los lobbies"))
        assertContrato(lecturas.listarPublicosActivos())
    }

    @Test
    fun exitoConCodigoInesperadoOPayloadNuloEsErrorDeContrato() = runBlocking {
        server.enqueue(ok("[]", code = "UPDATED"))
        server.enqueue(ok("null"))
        server.enqueue(ok("[]", status = 201))
        repeat(3) { assertContrato(lecturas.listarPublicosActivos()) }
    }

    // ---------- Utilidades ----------

    private fun <T> exito(resultado: ApiCallResult<T>): T {
        assertTrue("Se esperaba éxito y se obtuvo $resultado", resultado is ApiCallResult.Success)
        return (resultado as ApiCallResult.Success).data.payload!!
    }

    private fun assertContrato(resultado: ApiCallResult<*>) {
        assertTrue("Se esperaba error de contrato y se obtuvo $resultado", resultado is ApiCallResult.Failure)
        assertEquals(ApiFailureKind.INVALID_JSON, (resultado as ApiCallResult.Failure).kind)
    }

    private fun comprobarGet(request: RecordedRequest, path: String, vararg query: Pair<String, String>) {
        assertEquals("GET", request.method)
        assertEquals(path, request.requestUrl?.encodedPath)
        assertEquals("Bearer $TOKEN", request.getHeader("Authorization"))
        assertEquals(query.map { it.first }.toSet(), request.requestUrl?.queryParameterNames.orEmpty())
        query.forEach { (nombre, valor) -> assertEquals(valor, request.requestUrl?.queryParameter(nombre)) }
        assertEquals(0L, request.bodySize)
    }

    private fun ok(payload: String, code: String = "OK", status: Int = 200) =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json")
            .setBody("""{"data":{"success":true,"code":"$code","message":"Consulta exitosa","payload":$payload}}""")

    private fun negocio(status: Int, code: String, message: String) =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json")
            .setBody("""{"data":{"success":false,"code":"$code","message":"$message","payload":null}}""")

    private fun categoriaJson(id: String, bandera: Int) =
        """{"id":"$id","nombre":"Categoria $id","requiereVerificacionEdad":$bandera}"""

    private fun publicoJson(
        id: String = "lobby-1",
        cupo: Int = 10,
        confirmados: Int? = 0,
        estado: String = "ACTIVO",
    ) = """{"id":"$id","organizadorId":"usuario-crud","categoriaId":"categoria-crud","titulo":"Encuentro de prueba",""" +
        """"descripcion":"Encuentro ficticio","fechaHora":"2027-01-30T15:00:00","zonaId":"America/La_Paz",""" +
        """"cupoMaximo":$cupo,"tipoAcceso":"AUTOMATICO","visibilidad":"PUBLICO","nivel":"PRINCIPIANTE",""" +
        """"estado":"$estado","latitud":-16.5,"longitud":-68.13,"nombreLugar":"Lugar ficticio",""" +
        """"categoria":"Ajedrez","organizador":"Organizador de prueba"""" +
        (if (confirmados != null) ""","participantesConfirmados":$confirmados""" else "") + "}"

    private fun misLobbyJson(
        id: String,
        organizadorId: String = "otro-organizador",
        esOrganizador: Int = 0,
        estadoParticipacion: String? = "CONFIRMADA",
        estado: String = "ACTIVO",
    ): String {
        val participacion = estadoParticipacion?.let { "\"$it\"" } ?: "null"
        return """{"id":"$id","organizadorId":"$organizadorId","categoriaId":"categoria-crud","titulo":"T $id",""" +
            """"descripcion":"D","fechaHora":"2027-01-30T15:00:00","zonaId":"America/La_Paz","cupoMaximo":5,""" +
            """"tipoAcceso":"AUTOMATICO","visibilidad":"PRIVADO","nivel":"AVANZADO","estado":"$estado",""" +
            """"categoria":"Ajedrez","organizador":"Org","esOrganizador":$esOrganizador,""" +
            """"estadoParticipacion":$participacion,"participantesConfirmados":2}"""
    }

    private fun detalleJson(id: String = "lobby-1", organizadorId: String = "usuario-crud", confirmados: Int = 0) =
        """{"id":"$id","organizadorId":"$organizadorId","categoriaId":"categoria-crud","titulo":"Encuentro",""" +
            """"descripcion":"Ficticio","fechaHora":"2027-01-30T15:00:00","zonaId":"America/La_Paz","cupoMaximo":5,""" +
            """"tipoAcceso":"CON_APROBACION","visibilidad":"PUBLICO","nivel":"PRINCIPIANTE","estado":"ACTIVO",""" +
            """"latitud":-16.5,"longitud":-68.13,"nombreLugar":"Lugar ficticio","direccion":"Av. Siempre Viva",""" +
            """"referencia":"","categoria":"Ajedrez","organizador":"Org","participantesConfirmados":$confirmados}"""

    private fun lobbyCategoriaJson(categoriaId: String) =
        """{"id":"l1","titulo":"T","descripcion":"D","categoriaId":"$categoriaId","fechaHora":"2027-01-30T15:00:00",""" +
            """"cupoMaximo":3,"estado":"ACTIVO","participantesConfirmados":1}"""

    private fun lobbyAdminJson() =
        """{"id":"id-ejemplo","organizadorId":"usuario-crud","categoriaId":"categoria-crud","titulo":"Encuentro",""" +
            """"descripcion":"Ficticio","fechaHora":"2027-01-30T15:00:00","zonaId":"America/La_Paz","cupoMaximo":1,""" +
            """"tipoAcceso":"AUTOMATICO","visibilidad":"PUBLICO","nivel":"PRINCIPIANTE","estado":"PENDIENTE_MODERACION"}"""

    private companion object {
        const val TOKEN = "token-ficticio"
        const val ACTOR = "usuario-local-prueba-1"
    }
}
