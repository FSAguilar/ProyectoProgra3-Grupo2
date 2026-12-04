package com.example.vamospues.data.remote.weather

import com.example.vamospues.model.ZONA_PRONOSTICO
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.LocalDate

/**
 * Consulta real opcional: `VAMOSPUES_OPENMETEO_LIVE=true`. Usa solo un lugar público
 * (Plaza Murillo, La Paz, fixture del contrato P-00); nunca ubicaciones de lobbies.
 */
class WeatherRemoteLiveTest {
    @Test
    fun consultaPronosticoRealDeLaPaz() {
        assumeTrue(System.getenv("VAMOSPUES_OPENMETEO_LIVE") == "true")
        when (val resultado = runBlocking { WeatherRemoteDataSource.crear().obtenerPronostico(-16.4956, -68.1336) }) {
            is Resultado.Error -> fail(resultado.mensaje)
            is Resultado.Exito -> {
                val horas = resultado.datos
                assertEquals("7 días × 24 horas", WeatherRemoteDataSource.DIAS_PRONOSTICO * 24, horas.size)
                assertEquals(LocalDate.now(ZONA_PRONOSTICO), horas.first().fechaHora.toLocalDate())
                assertTrue(horas.any { it.temperaturaCelsius != null && it.condicion != null })
            }
        }
    }
}
