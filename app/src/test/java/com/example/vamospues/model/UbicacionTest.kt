package com.example.vamospues.model

import org.junit.Assert.assertEquals
import org.junit.Test

class UbicacionTest {
    @Test
    fun coordenadasIgualesDanDistanciaCero() {
        val punto = ubicacion(-16.5, -68.15)
        assertEquals(0.0, punto.calcularDistanciaA(ubicacion(-16.5, -68.15)), 0.0)
    }

    @Test
    fun distanciaEsSimetrica() {
        val laPaz = ubicacion(-16.5, -68.15)
        val sucre = ubicacion(-19.04, -65.26)
        assertEquals(laPaz.calcularDistanciaA(sucre), sucre.calcularDistanciaA(laPaz), 0.001)
    }

    @Test
    fun unGradoSobreElEcuadorMideCercaDe111Kilometros() {
        assertEquals(111_195.0, ubicacion(0.0, 0.0).calcularDistanciaA(ubicacion(0.0, 1.0)), 1.0)
    }

    private fun ubicacion(latitud: Double, longitud: Double) =
        Ubicacion(latitud, longitud, "", "", "")
}
