package com.example.vamospues.data.remote.location

import com.example.vamospues.BuildConfig
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Test

class LocationRemoteLiveTest {
    @Test
    fun buscaPlazaMurilloEnBolivia() {
        assumeTrue("Prueba real habilitada solo manualmente.", System.getenv("VAMOSPUES_GEOAPIFY_LIVE") == "true")
        assertTrue("Falta configurar la clave de Geoapify.", BuildConfig.GEOAPIFY_API_KEY.isNotBlank())

        when (val respuesta = runBlocking { LocationRemoteDataSource.crear().buscar("Plaza Murillo, La Paz, Bolivia") }) {
            is Resultado.Error -> fail(respuesta.mensaje)
            is Resultado.Exito -> assertTrue(
                "No se encontró un resultado cerca de Plaza Murillo, La Paz.",
                respuesta.datos.any {
                    it.ubicacion.latitud in -16.51..-16.48 && it.ubicacion.longitud in -68.15..-68.12
                },
            )
        }
    }
}
