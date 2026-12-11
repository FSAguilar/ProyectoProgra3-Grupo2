package com.upb.vamospues.data.remote

import com.upb.vamospues.data.auth.NotificadorAccesoRestringido
import com.upb.vamospues.data.auth.PerfilPrivado
import com.upb.vamospues.data.auth.ProveedorIdToken
import com.upb.vamospues.data.remote.vamospues.common.ApiEnvelopeConverter
import com.upb.vamospues.data.remote.vamospues.usuarios.PerfilApiService
import com.upb.vamospues.data.remote.vamospues.usuarios.PerfilRemotoRetrofit
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.RolUsuario
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

class PerfilRemotoRetrofitTest {
    private lateinit var server: MockWebServer
    private lateinit var perfilRemoto: PerfilRemotoRetrofit
    private var notificacion403Recibida = false

    private val identidadValida = UsuarioAutenticado("uid-123", "test@vamospues.com")
    private val proveedorTokenValido = ProveedorIdToken { identidad ->
        if (identidad === identidadValida) Resultado.Exito("token-firebase-valido")
        else Resultado.Error("Token no disponible")
    }

    @Before
    fun setup() {
        server = MockWebServer()
        server.start()

        val retrofit = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(ApiEnvelopeConverter())
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        val service = retrofit.create(PerfilApiService::class.java)
        val notificador = NotificadorAccesoRestringido { notificacion403Recibida = true }

        perfilRemoto = PerfilRemotoRetrofit(
            proveedorToken = proveedorTokenValido,
            service = service,
            notificadorRestringido = notificador,
        )
    }

    @After
    fun teardown() {
        server.shutdown()
    }

    @Test
    fun obtenerMiPerfil_exitoso_mapeaPerfilPrivado() = runBlocking {
        val json = """
            {
              "data": {
                "success": true,
                "code": "OK",
                "message": "Perfil recuperado",
                "payload": {
                  "id": "uid-123",
                  "nombre": "Juan Pérez",
                  "email": "test@vamospues.com",
                  "reputacionKarma": 10,
                  "estado": "ACTIVA",
                  "rol": "USUARIO"
                }
              }
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(json))

        val resultado = perfilRemoto.obtenerMiPerfil(identidadValida)
        assertTrue(resultado is Resultado.Exito)

        val perfil = (resultado as Resultado.Exito).datos
        assertNotNull(perfil)
        assertEquals("uid-123", perfil?.id)
        assertEquals("Juan Pérez", perfil?.nombre)
        assertEquals("test@vamospues.com", perfil?.email)
        assertEquals(10, perfil?.reputacionKarma)
        assertEquals(EstadoCuenta.ACTIVA, perfil?.estado)
        assertEquals(RolUsuario.USUARIO, perfil?.rol)

        val request = server.takeRequest()
        assertEquals("/functions/vp2-me", request.path)
        assertTrue(request.body.readUtf8().contains("token-firebase-valido"))
    }

    @Test
    fun obtenerMiPerfil_404UserNotFound_retornaExitoNull() = runBlocking {
        val json = """
            {
              "data": {
                "success": false,
                "code": "USER_NOT_FOUND",
                "message": "Usuario no encontrado",
                "payload": null
              }
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(404).setBody(json))

        val resultado = perfilRemoto.obtenerMiPerfil(identidadValida)
        assertTrue(resultado is Resultado.Exito)
        assertNull((resultado as Resultado.Exito).datos)
    }

    @Test
    fun obtenerMiPerfil_403Forbidden_notificaYRetornaError() = runBlocking {
        val json = """
            {
              "data": {
                "success": false,
                "code": "FORBIDDEN",
                "message": "Acceso restringido",
                "payload": null
              }
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(403).setBody(json))

        val resultado = perfilRemoto.obtenerMiPerfil(identidadValida)
        assertTrue(resultado is Resultado.Error)
        assertTrue(notificacion403Recibida)
    }

    @Test
    fun obtenerMiPerfil_idMismatch_retornaError() = runBlocking {
        val json = """
            {
              "data": {
                "success": true,
                "code": "OK",
                "message": "Perfil de otro usuario",
                "payload": {
                  "id": "otro-uid-456",
                  "nombre": "Intruso",
                  "email": "intruso@vamospues.com",
                  "reputacionKarma": 0,
                  "estado": "ACTIVA",
                  "rol": "USUARIO"
                }
              }
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(200).setBody(json))

        val resultado = perfilRemoto.obtenerMiPerfil(identidadValida)
        assertTrue(resultado is Resultado.Error)
        assertEquals(
            "El ID del perfil no coincide con la identidad solicitante.",
            (resultado as Resultado.Error).mensaje,
        )
    }

    @Test
    fun crearMiPerfil_exitoso_retornaPerfilPrivado() = runBlocking {
        val json = """
            {
              "data": {
                "success": true,
                "code": "CREATED",
                "message": "Perfil creado",
                "payload": {
                  "id": "uid-123",
                  "nombre": "Nuevo Usuario",
                  "email": "test@vamospues.com",
                  "reputacionKarma": 0,
                  "estado": "ACTIVA",
                  "rol": "USUARIO"
                }
              }
            }
        """.trimIndent()

        server.enqueue(MockResponse().setResponseCode(201).setBody(json))

        val resultado = perfilRemoto.crearMiPerfil(identidadValida, "Nuevo Usuario")
        assertTrue(resultado is Resultado.Exito)

        val perfil = (resultado as Resultado.Exito).datos
        assertEquals("Nuevo Usuario", perfil.nombre)
        assertEquals(RolUsuario.USUARIO, perfil.rol)
    }
}
