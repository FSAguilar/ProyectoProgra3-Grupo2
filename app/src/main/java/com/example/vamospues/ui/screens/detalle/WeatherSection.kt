package com.example.vamospues.ui.screens.detalle

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.vamospues.model.Pronostico
import com.example.vamospues.ui.components.WeatherCard
import com.example.vamospues.ui.theme.MyApplicationTheme
import java.time.Instant
import java.time.LocalDateTime

private const val TextoFueraDeHorizonte =
    "Todavía no hay información meteorológica disponible para esta fecha. El pronóstico cubre los próximos 7 días."
private const val TextoEventoPasado = "El evento ya pasó; no se muestra pronóstico."
private const val TextoSinDatos = "Open-Meteo no tiene datos para la hora del evento."
private const val TextoPrivado = "El pronóstico no se consulta para lobbies privados."

/** Traduce [WeatherUiState] a [WeatherCard]. [WeatherUiState.Inactivo] no dibuja nada. */
@Composable
fun WeatherSection(
    state: WeatherUiState,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    when (state) {
        WeatherUiState.Inactivo -> Unit
        WeatherUiState.Cargando -> WeatherCard(pronostico = null, cargando = true, modifier = modifier)
        is WeatherUiState.ConPronostico -> WeatherCard(
            pronostico = state.pronostico,
            cargando = state.actualizando,
            actualizadoEnMillis = state.actualizadoEnMillis,
            desactualizado = state.desactualizado,
            error = state.aviso,
            onReintentar = onReintentar,
            modifier = modifier,
        )
        is WeatherUiState.NoDisponible -> WeatherCard(
            pronostico = null,
            cargando = state.actualizando,
            mensajeNoDisponible = state.motivo.texto(),
            error = state.aviso,
            onReintentar = onReintentar,
            modifier = modifier,
        )
        is WeatherUiState.Error -> WeatherCard(
            pronostico = null,
            error = state.mensaje,
            onReintentar = onReintentar,
            modifier = modifier,
        )
    }
}

private fun MotivoClimaNoDisponible.texto(): String = when (this) {
    MotivoClimaNoDisponible.FUERA_DE_HORIZONTE -> TextoFueraDeHorizonte
    MotivoClimaNoDisponible.EVENTO_PASADO -> TextoEventoPasado
    MotivoClimaNoDisponible.SIN_DATOS -> TextoSinDatos
    MotivoClimaNoDisponible.UBICACION_PRIVADA -> TextoPrivado
}

// ---------- Previews (datos ficticios) ----------

internal val pronosticoPreview = Pronostico(
    fechaHora = LocalDateTime.of(2026, 12, 5, 19, 0),
    latitud = -16.496,
    longitud = -68.134,
    temperaturaCelsius = 11.6,
    probabilidadPrecipitacion = 35,
    codigoWmo = 61,
    vientoKmH = 12.4,
)
private val guardadoPreview = Instant.parse("2026-12-03T18:05:00Z").toEpochMilli()

@Composable
private fun PreviewSeccion(state: WeatherUiState) {
    MyApplicationTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp)) { WeatherSection(state = state, onReintentar = {}) }
        }
    }
}

@Preview(name = "Vigente · Claro", widthDp = 360)
@Preview(name = "Vigente · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SeccionVigentePreview() = PreviewSeccion(
    WeatherUiState.ConPronostico(pronosticoPreview, guardadoPreview, desactualizado = false),
)

@Preview(name = "Actualizando · Claro", widthDp = 360)
@Preview(name = "Actualizando · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SeccionActualizandoPreview() = PreviewSeccion(
    WeatherUiState.ConPronostico(pronosticoPreview, guardadoPreview, desactualizado = true, actualizando = true),
)

@Preview(name = "Desactualizado sin conexión · Claro", widthDp = 360)
@Preview(name = "Desactualizado sin conexión · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SeccionDesactualizadoPreview() = PreviewSeccion(
    WeatherUiState.ConPronostico(
        pronosticoPreview, guardadoPreview, desactualizado = true, aviso = "No se pudo conectar con Open-Meteo",
    ),
)

@Preview(name = "Cargando · Claro", widthDp = 360)
@Preview(name = "Cargando · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SeccionCargandoPreview() = PreviewSeccion(WeatherUiState.Cargando)

@Preview(name = "Fuera de horizonte · Claro", widthDp = 360)
@Preview(name = "Fuera de horizonte · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SeccionFueraDeHorizontePreview() =
    PreviewSeccion(WeatherUiState.NoDisponible(MotivoClimaNoDisponible.FUERA_DE_HORIZONTE))

@Preview(name = "Evento pasado · Claro", widthDp = 360)
@Composable
private fun SeccionEventoPasadoPreview() =
    PreviewSeccion(WeatherUiState.NoDisponible(MotivoClimaNoDisponible.EVENTO_PASADO))

@Preview(name = "Sin datos para la hora · Claro", widthDp = 360)
@Composable
private fun SeccionSinDatosPreview() =
    PreviewSeccion(WeatherUiState.NoDisponible(MotivoClimaNoDisponible.SIN_DATOS))

@Preview(name = "Lobby privado · Claro", widthDp = 360)
@Composable
private fun SeccionPrivadoPreview() =
    PreviewSeccion(WeatherUiState.NoDisponible(MotivoClimaNoDisponible.UBICACION_PRIVADA))

@Preview(name = "Error · Claro", widthDp = 360)
@Preview(name = "Error · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SeccionErrorPreview() = PreviewSeccion(WeatherUiState.Error("No se pudo conectar con Open-Meteo"))
