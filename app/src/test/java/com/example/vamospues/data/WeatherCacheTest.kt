package com.example.vamospues.data

import com.example.vamospues.model.Pronostico
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class WeatherCacheTest {
    private val inicio = LocalDateTime.of(2026, 12, 3, 0, 0)
    private val guardado = 1_000_000L
    private val cache = WeatherCache(
        pronosticos = (0 until 48).map { hora(inicio.plusHours(it.toLong()), temperatura = it.toDouble()) } +
            hora(inicio.plusHours(48), temperatura = null),
        cachedAt = guardado,
        fullySynced = true,
        horizonteInicio = inicio,
        horizonteFin = inicio.plusHours(48),
    )

    @Test
    fun sinConsultaNoInventaPronostico() {
        assertEquals(PronosticoEvento.SinConsulta, WeatherCache().pronosticoPara(inicio, guardado))
        assertEquals(EstadoCacheClima.SIN_CONSULTA, WeatherCache().estado(guardado))
    }

    @Test
    fun usaLaHoraQueContieneAlEventoYNoLaActual() {
        val evento = inicio.plusHours(19).plusMinutes(30)
        val resultado = cache.pronosticoPara(evento, guardado) as PronosticoEvento.Disponible
        assertEquals(inicio.plusHours(19), resultado.pronostico.fechaHora)
        assertEquals(19.0, resultado.pronostico.temperaturaCelsius!!, 0.0)
        assertTrue(resultado.vigente)
    }

    @Test
    fun fueraDelHorizonteONoDescargadoNoSeSustituye() {
        val despues = cache.pronosticoPara(inicio.plusHours(49), guardado)
        val antes = cache.pronosticoPara(inicio.minusMinutes(1), guardado)
        assertEquals(MotivoSinPronostico.FUERA_DE_HORIZONTE, (despues as PronosticoEvento.NoDisponible).motivo)
        assertEquals(MotivoSinPronostico.FUERA_DE_HORIZONTE, (antes as PronosticoEvento.NoDisponible).motivo)
    }

    @Test
    fun horaSinValoresSeInformaComoSinDatos() {
        val resultado = cache.pronosticoPara(inicio.plusHours(48), guardado) as PronosticoEvento.NoDisponible
        assertEquals(MotivoSinPronostico.SIN_DATOS_PARA_LA_HORA, resultado.motivo)
    }

    @Test
    fun vigenciaDeSesentaMinutosYEstadoDesactualizado() {
        val limite = guardado + VIGENCIA_PRONOSTICO.toMillis()
        assertTrue(cache.esVigente(limite - 1))
        assertFalse(cache.esVigente(limite))
        assertEquals(EstadoCacheClima.DESACTUALIZADA, cache.estado(limite))
        assertFalse("Un reloj anterior al guardado no se considera vigente", cache.esVigente(guardado - 1))
        assertFalse("Consulta incompleta nunca es vigente", cache.copy(fullySynced = false).esVigente(guardado))
        val viejo = cache.pronosticoPara(inicio.plusHours(10), limite) as PronosticoEvento.Disponible
        assertFalse(viejo.vigente)
    }

    @Test
    fun consultaVaciaNoTieneHorizonte() {
        val vacia = WeatherCache(cachedAt = guardado, fullySynced = false)
        val resultado = vacia.pronosticoPara(inicio, guardado) as PronosticoEvento.NoDisponible
        assertEquals(MotivoSinPronostico.FUERA_DE_HORIZONTE, resultado.motivo)
    }

    private fun hora(fechaHora: LocalDateTime, temperatura: Double?) =
        Pronostico(fechaHora, -16.496, -68.134, temperatura, temperatura?.let { 10 }, temperatura?.let { 2 }, temperatura?.let { 5.0 })
}
