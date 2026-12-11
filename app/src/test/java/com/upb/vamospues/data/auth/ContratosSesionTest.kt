package com.upb.vamospues.data.auth

import com.upb.vamospues.data.mappers.aDominio
import com.upb.vamospues.data.mappers.aEntity
import com.upb.vamospues.data.remote.vamospues.usuarios.UsuarioDto
import com.upb.vamospues.model.Administrador
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.UsuarioAutenticado
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.RolUsuario
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContratosSesionTest {
    private val identidad = UsuarioAutenticado("uid", "usuario@example.test")
    private val perfil = PerfilPrivado(
        id = identidad.uid,
        nombre = "Revisor",
        email = identidad.email,
        reputacionKarma = 0,
        estado = EstadoCuenta.ACTIVA,
        rol = RolUsuario.REVISOR,
    )

    @Test
    fun historicosMantienenCompatibilidadYRoomNoPersisteRol() {
        val usuario = Usuario("local", "Local", "local@example.test", 3, EstadoCuenta.SUSPENDIDA)
        val admin = Administrador("admin", "Admin", "admin@example.test", 1)
        val publico = UsuarioDto("publico", "Público", 0, "ACTIVA").aDominio()

        assertEquals(RolUsuario.USUARIO, usuario.rol)
        assertEquals(EstadoCuenta.SUSPENDIDA, usuario.estado)
        assertEquals(RolUsuario.ADMINISTRADOR, admin.rol)
        assertEquals(RolUsuario.USUARIO, publico.rol)
        assertEquals(RolUsuario.USUARIO, perfil.aUsuario().aEntity().aDominio().rol)
    }

    @Test
    fun soloSesionActivaExponeActorYConservaRolPrivado() = runTest {
        val remoto = FakePerfilRemoto()
        val sesion = FakeSesionRepository()
        assertEquals(Resultado.Exito(null), remoto.obtenerMiPerfil(identidad))

        for (estado in listOf(
            EstadoSesion.Cargando,
            EstadoSesion.SinSesion,
            EstadoSesion.RequierePerfil(identidad),
            EstadoSesion.Restringida(EstadoCuenta.BANEADA),
            EstadoSesion.Error("Perfil no disponible"),
        )) {
            sesion.publicar(estado)
            assertNull(sesion.obtenerUsuarioActual())
            assertNull(sesion.observarUsuarioActual().first())
        }

        remoto.respuesta = Resultado.Exito(perfil)
        val respuesta = remoto.obtenerMiPerfil(identidad) as Resultado.Exito
        sesion.publicar(EstadoSesion.Activa(requireNotNull(respuesta.datos).aUsuario()))
        assertEquals(RolUsuario.REVISOR, sesion.obtenerUsuarioActual()?.rol)
        assertEquals(identidad.uid, sesion.observarUsuarioActual().first()?.id)

        sesion.cerrarSesion()
        assertNull(sesion.obtenerUsuarioActual())
    }
}

internal class FakeSesionRepository : SesionRepository {
    private val estado = MutableStateFlow<EstadoSesion>(EstadoSesion.Cargando)
    override val estadoSesion = estado.asStateFlow()

    fun publicar(nuevoEstado: EstadoSesion) {
        estado.value = nuevoEstado
    }

    override suspend fun completarPerfil(nombre: String): Resultado<Unit> = Resultado.Exito(Unit)
    override suspend fun reintentar(): Resultado<Unit> = Resultado.Exito(Unit)

    override suspend fun cerrarSesion(): Resultado<Unit> {
        publicar(EstadoSesion.SinSesion)
        return Resultado.Exito(Unit)
    }
}

internal class FakePerfilRemoto : PerfilRemoto {
    var respuesta: Resultado<PerfilPrivado?> = Resultado.Exito(null)

    override suspend fun obtenerMiPerfil(identidad: UsuarioAutenticado): Resultado<PerfilPrivado?> =
        respuesta

    override suspend fun crearMiPerfil(identidad: UsuarioAutenticado, nombre: String): Resultado<PerfilPrivado> =
        Resultado.Error("Creación sin configurar en el fake.")

    override suspend fun actualizarMiPerfil(
        identidad: UsuarioAutenticado,
        nombre: String,
    ): Resultado<PerfilPrivado> = Resultado.Error("Actualización sin configurar en el fake.")
}
