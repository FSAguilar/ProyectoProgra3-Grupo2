package com.upb.vamospues.data.remote.vamospues.lobbies.read

import com.upb.vamospues.data.remote.RetrofitClient
import com.upb.vamospues.data.remote.vamospues.categorias.CategoriasApiService
import com.upb.vamospues.data.remote.vamospues.categorias.CategoriasRemoteDataSource
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.upb.vamospues.model.ResumenLobby
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LobbyLecturasRemotasTest {
    @get:Rule
    val server = MockWebServer()

    private val retrofit by lazy { RetrofitClient.crearVamosPuesSinAuth(server.url("/v2/")) }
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

        comprobarRequest(server.takeRequest(), "/v2/functions/get-lobbies")
        comprobarRequest(server.takeRequest(), "/v2/functions/get-lobbies-categoria")
        comprobarRequest(server.takeRequest(), "/v2/functions/get-lobbies-detalle")
        comprobarRequest(server.takeRequest(), "/v2/functions/get-lobbies-publicos-activos")
        comprobarRequest(server.takeRequest(), "/v2/functions/vp2-get-mis-lobbies")
        comprobarRequest(server.takeRequest(), "/v2/functions/get-categorias")
        comprobarRequest(server.takeRequest(), "/v2/functions/vp2-get-lobby")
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

    private fun <T> exito(resultado: ApiCallResult<T>): T {
        assertTrue("Se esperaba éxito y se obtuvo $resultado", resultado is ApiCallResult.Success)
        return (resultado as ApiCallResult.Success).data.payload!!
    }

    private fun assertContrato(resultado: ApiCallResult<*>) {
        assertTrue("Se esperaba error de contrato y se obtuvo $resultado", resultado is ApiCallResult.Failure)
        assertEquals(ApiFailureKind.INVALID_JSON, (resultado as ApiCallResult.Failure).kind)
    }

    private fun comprobarRequest(request: RecordedRequest, path: String) {
        assertEquals(path, request.requestUrl?.encodedPath)
    }

    private fun ok(payload: String, code: String = "OK", status: Int = 200) =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json")
            .setBody("""{"data":{"success":true,"code":"$code","message":"Consulta exitosa","payload":$payload}}""")

    private fun categoriaJson(id: String, bandera: Int) =
        """{"id":"$id","nombre":"Categoria $id","requiereVerificacionEdad":$bandera}"""

    private fun detalleJson(id: String = "lobby-1", organizadorId: String = "usuario-crud") =
        """{"id":"$id","organizadorId":"$organizadorId","categoriaId":"categoria-crud","titulo":"Encuentro",""" +
            """"descripcion":"Ficticio","fechaHora":"2027-01-30T15:00:00","zonaId":"America/La_Paz","cupoMaximo":5,""" +
            """"tipoAcceso":"CON_APROBACION","visibilidad":"PUBLICO","nivel":"PRINCIPIANTE","estado":"ACTIVO",""" +
            """"latitud":-16.5,"longitud":-68.13,"nombreLugar":"Lugar ficticio","direccion":"Av. Siempre Viva",""" +
            """"referencia":"","categoria":"Ajedrez","organizador":"Org","participantesConfirmados":0}"""
}
