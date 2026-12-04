package com.example.vamospues.data.remote.calendar

import com.example.vamospues.BuildConfig
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.time.Year

class CalendarRemoteLiveTest {
    @Test
    fun consultaFeriadosRealesDeBolivia() {
        assumeTrue(System.getenv("VAMOSPUES_CALENDARIFIC_LIVE") == "true")
        assumeTrue("CALENDARIFIC_API_KEY ausente.", BuildConfig.CALENDARIFIC_API_KEY.isNotBlank())
        val anio = Year.now().value
        when (val resultado = runBlocking { CalendarRemoteDataSource.crear().obtenerFeriados("BO", anio) }) {
            is Resultado.Error -> fail(resultado.mensaje)
            is Resultado.Exito -> assertTrue(
                "Se esperaban feriados de Bolivia para el año consultado.",
                resultado.datos.isNotEmpty() && resultado.datos.all { it.pais == "BO" && it.fecha.year == anio },
            )
        }
    }
}
