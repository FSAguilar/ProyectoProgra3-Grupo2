package com.example.vamospues.ui.screens.detalle

import com.example.vamospues.model.Lobby
import com.example.vamospues.model.Pronostico
import com.example.vamospues.model.ResumenLobby
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.model.ZONA_PRONOSTICO
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Contrato mínimo de presentación para pedir el clima de un lobby.
 *
 * Se construye desde el [Lobby] persistido ([desde]) y no desde el resumen formateado de
 * `DetalleLobbyUi`. [fechaHora] es la hora local del evento en [zona] (por contrato P-00,
 * `America/La_Paz`); [fechaHoraLocalPronostico] la expresa en la zona de Open-Meteo.
 * Si [esPublica] es `false` las coordenadas nunca se envían a Open-Meteo.
 */
data class ConsultaClima(
    val latitud: Double,
    val longitud: Double,
    val fechaHora: LocalDateTime,
    val esPublica: Boolean,
    val zona: ZoneId = ZONA_PRONOSTICO,
) {
    val fechaHoraLocalPronostico: LocalDateTime
        get() = fechaHora.atZone(zona).withZoneSameInstant(ZONA_PRONOSTICO).toLocalDateTime()

    companion object {
        fun desde(resumen: ResumenLobby): ConsultaClima? {
            return ConsultaClima(
                latitud = resumen.latitud ?: return null,
                longitud = resumen.longitud ?: return null,
                fechaHora = resumen.fechaHora,
                esPublica = resumen.visibilidad == Visibilidad.PUBLICO,
                zona = resumen.zona ?: return null,
            )
        }

        fun desde(lobby: Lobby, zona: ZoneId = lobby.zona): ConsultaClima = ConsultaClima(
            latitud = lobby.ubicacion.latitud,
            longitud = lobby.ubicacion.longitud,
            fechaHora = lobby.fechaHora,
            esPublica = lobby.esPublico(),
            zona = zona,
        )
    }
}

enum class MotivoClimaNoDisponible {
    /** El evento está más allá de los 7 días que cubre el pronóstico (o fuera de las horas descargadas). */
    FUERA_DE_HORIZONTE,

    /** El evento fue en un día anterior: no se muestra pronóstico. */
    EVENTO_PASADO,

    /** El proveedor no entregó valores para la hora del evento. */
    SIN_DATOS,

    /** Lobby privado: sus coordenadas no se comparten con Open-Meteo. */
    UBICACION_PRIVADA,
}

sealed interface WeatherUiState {
    /** No hay lobby que consultar; la tarjeta no se muestra. */
    data object Inactivo : WeatherUiState

    /** Primera carga sin nada en caché. */
    data object Cargando : WeatherUiState

    data class ConPronostico(
        val pronostico: Pronostico,
        val actualizadoEnMillis: Long,
        val desactualizado: Boolean,
        val actualizando: Boolean = false,
        /** Error remoto no bloqueante: el pronóstico guardado sigue visible. */
        val aviso: String? = null,
    ) : WeatherUiState

    data class NoDisponible(
        val motivo: MotivoClimaNoDisponible,
        val actualizando: Boolean = false,
        val aviso: String? = null,
    ) : WeatherUiState

    /** Sin caché utilizable y la consulta falló (red, respuesta o Room). */
    data class Error(val mensaje: String) : WeatherUiState
}
