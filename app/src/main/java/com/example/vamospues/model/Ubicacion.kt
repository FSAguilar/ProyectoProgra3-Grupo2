package com.example.vamospues.model

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

private const val RADIO_MEDIO_TERRESTRE_METROS = 6_371_008.8

class Ubicacion(
    val latitud: Double,
    val longitud: Double,
    val nombreLugar: String,
    val direccion: String,
    val referencia: String,
) {
    fun calcularDistanciaA(otra: Ubicacion): Double {
        val latitudInicial = Math.toRadians(latitud)
        val latitudFinal = Math.toRadians(otra.latitud)
        val deltaLatitud = latitudFinal - latitudInicial
        val deltaLongitud = Math.toRadians(otra.longitud - longitud)
        val senoMediaLatitud = sin(deltaLatitud / 2.0)
        val senoMediaLongitud = sin(deltaLongitud / 2.0)
        val haversine = senoMediaLatitud * senoMediaLatitud +
            cos(latitudInicial) * cos(latitudFinal) * senoMediaLongitud * senoMediaLongitud
        return 2.0 * RADIO_MEDIO_TERRESTRE_METROS * asin(sqrt(haversine.coerceIn(0.0, 1.0)))
    }
}
