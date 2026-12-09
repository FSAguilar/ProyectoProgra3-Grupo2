package com.example.vamospues.data.remote.vamospues.categorias

import com.example.vamospues.data.mappers.aActualizarCategoriaDto
import com.example.vamospues.data.mappers.aCrearCategoriaDto
import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.data.remote.vamospues.common.ApiFailureKind
import com.example.vamospues.model.Categoria
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** CRUD de categorías como capa de datos administrativa; solo contra MockWebServer. */
class CategoriasRemoteTest {
    @get:Rule
    val server = MockWebServer()

    private val source by lazy {
        CategoriasRemoteDataSource(
            RetrofitClient.crearVamosPues(server.url("/v2/")) { "token-ficticio" }
                .create(CategoriasApiService::class.java),
        )
    }

    @Test
    fun crearActualizarYEliminarRespetanRutasYCuerpos() = runBlocking {
        val categoria = Categoria("cat-prueba", "Ajedrez de prueba", requiereVerificacionEdad = true)

        server.enqueue(respuesta(201, "CREATED", categoriaJson(1)))
        val creada = source.crear(categoria.aCrearCategoriaDto()) as ApiCallResult.Success
        assertEquals(201, creada.httpStatus)
        assertEquals("CREATED", creada.data.code)
        comprobarPost(
            "/v2/functions/crear-categoria",
            """{"id":"cat-prueba","nombre":"Ajedrez de prueba","requiereVerificacionEdad":1}""",
        )

        server.enqueue(respuesta(200, "UPDATED", categoriaJson(0)))
        source.actualizar("cat-prueba", Categoria("x", "Cambio", false).aActualizarCategoriaDto())
        comprobarPost(
            "/v2/functions/actualizar-categoria?id=cat-prueba",
            """{"nombre":"Cambio","requiereVerificacionEdad":0}""",
        )

        server.enqueue(respuesta(200, "DELETED", categoriaJson(0)))
        assertEquals("DELETED", (source.eliminar("cat-prueba") as ApiCallResult.Success).data.code)
        comprobarPost("/v2/functions/eliminar-categoria?id=cat-prueba", null)
    }

    @Test
    fun erroresDeNegocioConservanHttpYCodigo() = runBlocking {
        val casos = listOf(
            Triple(409, "ALREADY_EXISTS", suspend { source.crear(CrearCategoriaDto("c", "n", 0)) }),
            Triple(400, "INVALID_DATA", suspend { source.crear(CrearCategoriaDto("c", "", 0)) }),
            Triple(404, "CATEGORY_NOT_FOUND", suspend { source.actualizar("c", ActualizarCategoriaDto("n", 0)) }),
            Triple(409, "HAS_DEPENDENCIES", suspend { source.eliminar("c") }),
            Triple(400, "MISSING_PARAMS", suspend { source.obtener("") }),
        )
        casos.forEach { (status, code, _) -> server.enqueue(respuesta(status, code, "null", success = false)) }
        casos.forEach { (status, code, llamada) ->
            val fallo = llamada() as ApiCallResult.Failure
            assertEquals(ApiFailureKind.BUSINESS, fallo.kind)
            assertEquals(status, fallo.httpStatus)
            assertEquals(code, fallo.data?.code)
        }
    }

    private fun comprobarPost(path: String, json: String?) {
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals(path, request.path)
        if (json == null) {
            assertEquals(0L, request.bodySize)
        } else {
            assertEquals(JsonParser.parseString(json), JsonParser.parseString(request.body.readUtf8()))
        }
    }

    private fun categoriaJson(bandera: Int) =
        """{"id":"cat-prueba","nombre":"Ajedrez de prueba","requiereVerificacionEdad":$bandera}"""

    private fun respuesta(status: Int, code: String, payload: String, success: Boolean = true) =
        MockResponse().setResponseCode(status).setHeader("Content-Type", "application/json")
            .setBody("""{"data":{"success":$success,"code":"$code","message":"Respuesta","payload":$payload}}""")
}
