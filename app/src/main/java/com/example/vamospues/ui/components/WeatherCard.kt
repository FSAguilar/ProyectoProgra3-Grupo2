package com.example.vamospues.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Air
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Dehaze
import androidx.compose.material.icons.outlined.Grain
import androidx.compose.material.icons.outlined.Thunderstorm
import androidx.compose.material.icons.outlined.Umbrella
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.vamospues.model.GrupoClima
import com.example.vamospues.model.Pronostico
import com.example.vamospues.model.ZONA_PRONOSTICO
import com.example.vamospues.ui.theme.MyApplicationTheme
import java.time.Instant
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

private const val Titulo = "Clima previsto"
private const val Consultando = "Consultando el pronóstico…"
private const val CondicionDesconocida = "Condición no disponible"
private const val SinValor = "—"
private const val Desactualizado = "El pronóstico guardado puede estar desactualizado."
private const val Reintentar = "Reintentar"
private const val Atribucion = "Weather data by Open-Meteo.com"
private const val UrlOpenMeteo = "https://open-meteo.com/"

private val formatoEvento = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.forLanguageTag("es"))
private val formatoActualizado = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.forLanguageTag("es"))

/**
 * Tarjeta de clima para la fecha y hora de un evento. Solo presenta datos recibidos.
 *
 * @param pronostico hora pronosticada; `null` mientras carga, si no hay pronóstico o si falló.
 * @param actualizadoEnMillis momento en que se guardó el pronóstico (epoch ms).
 * @param mensajeNoDisponible motivo por el que no hay pronóstico para la fecha (no es un error).
 * @param error error no bloqueante; con [pronostico] presente se muestra junto a los datos guardados.
 * @param onReintentar si no es `null` y hay [error], se muestra el botón Reintentar.
 */
@Composable
fun WeatherCard(
    pronostico: Pronostico?,
    modifier: Modifier = Modifier,
    cargando: Boolean = false,
    actualizadoEnMillis: Long? = null,
    desactualizado: Boolean = false,
    mensajeNoDisponible: String? = null,
    error: String? = null,
    onReintentar: (() -> Unit)? = null,
) {
    val colores = MaterialTheme.colorScheme
    val tipografia = MaterialTheme.typography
    Surface(
        shape = MaterialTheme.shapes.large,
        color = colores.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (pronostico != null) {
                ContenidoPronostico(pronostico)
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (mensajeNoDisponible != null || error != null) Icons.Outlined.CloudOff
                            else Icons.Outlined.Cloud,
                        contentDescription = null,
                        tint = colores.primary,
                    )
                    Text(Titulo, style = tipografia.titleMedium, modifier = Modifier.semantics { heading() })
                }
            }

            if (cargando) {
                if (pronostico == null) Text(Consultando, style = tipografia.bodyMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            mensajeNoDisponible?.let {
                Text(it, style = tipografia.bodyMedium, color = colores.onSurfaceVariant)
            }
            if (pronostico != null) {
                actualizadoEnMillis?.let {
                    Text(
                        "Actualizado: ${Instant.ofEpochMilli(it).atZone(ZONA_PRONOSTICO).format(formatoActualizado)}",
                        style = tipografia.labelSmall,
                        color = colores.onSurfaceVariant,
                    )
                }
                if (desactualizado) {
                    Text(Desactualizado, style = tipografia.bodySmall, color = colores.onSurfaceVariant)
                }
            }
            if (error != null) {
                Text(error, style = tipografia.bodySmall, color = colores.error)
                if (onReintentar != null) {
                    TextButton(onClick = onReintentar, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(Reintentar)
                    }
                }
            }
            if (pronostico != null) {
                Text(
                    text = buildAnnotatedString {
                        val estilo = SpanStyle(color = colores.primary, textDecoration = TextDecoration.Underline)
                        withLink(LinkAnnotation.Url(UrlOpenMeteo, TextLinkStyles(style = estilo))) {
                            append(Atribucion)
                        }
                    },
                    style = tipografia.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun ContenidoPronostico(pronostico: Pronostico) {
    val colores = MaterialTheme.colorScheme
    val tipografia = MaterialTheme.typography
    val condicion = pronostico.condicion?.descripcion ?: CondicionDesconocida
    val temperatura = pronostico.temperaturaCelsius?.let { "${it.roundToInt()} °C" } ?: SinValor
    Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Icon(
            imageVector = iconoClima(pronostico.condicion?.grupo),
            contentDescription = condicion,
            tint = colores.primary,
            modifier = Modifier.size(48.dp),
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(Titulo, style = tipografia.titleMedium, modifier = Modifier.semantics { heading() })
            Text(condicion, style = tipografia.bodyMedium)
        }
        Text(
            temperatura,
            style = tipografia.headlineSmall,
            color = colores.onSurface,
            modifier = Modifier.semantics { contentDescription = "Temperatura prevista $temperatura" },
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Dato(
            icono = Icons.Outlined.WaterDrop,
            texto = "Lluvia ${pronostico.probabilidadPrecipitacion?.let { "$it %" } ?: SinValor}",
            descripcion = "Probabilidad de lluvia",
        )
        Dato(
            icono = Icons.Outlined.Air,
            texto = "Viento ${pronostico.vientoKmH?.let { "${it.roundToInt()} km/h" } ?: SinValor}",
            descripcion = "Velocidad del viento",
        )
    }
    Text(
        "Pronóstico para ${pronostico.fechaHora.format(formatoEvento).replaceFirstChar { it.uppercase() }}",
        style = tipografia.labelSmall,
        color = colores.onSurface,
    )
}

@Composable
private fun Dato(icono: ImageVector, texto: String, descripcion: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "$descripcion: $texto" },
    ) {
        Icon(icono, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(texto, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun iconoClima(grupo: GrupoClima?): ImageVector = when (grupo) {
    GrupoClima.DESPEJADO -> Icons.Outlined.WbSunny
    GrupoClima.NUBES, null -> Icons.Outlined.Cloud
    GrupoClima.NIEBLA -> Icons.Outlined.Dehaze
    GrupoClima.LLOVIZNA -> Icons.Outlined.Grain
    GrupoClima.LLUVIA -> Icons.Outlined.Umbrella
    GrupoClima.NIEVE -> Icons.Outlined.AcUnit
    GrupoClima.TORMENTA -> Icons.Outlined.Thunderstorm
}

// ---------- Previews (datos ficticios, solo para diseño) ----------

private val pronosticoMuestra = Pronostico(
    fechaHora = LocalDateTime.of(2026, 12, 5, 19, 0),
    latitud = -16.496,
    longitud = -68.134,
    temperaturaCelsius = 11.6,
    probabilidadPrecipitacion = 35,
    codigoWmo = 61,
    vientoKmH = 12.4,
)
private val actualizadoMuestra = Instant.parse("2026-12-03T18:05:00Z").toEpochMilli()

@Composable
private fun PreviewCard(contenido: @Composable () -> Unit) {
    MyApplicationTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(16.dp)) { contenido() }
        }
    }
}

@Preview(name = "Pronóstico · Claro", widthDp = 360)
@Preview(name = "Pronóstico · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WeatherCardPreview() = PreviewCard {
    WeatherCard(pronostico = pronosticoMuestra, actualizadoEnMillis = actualizadoMuestra)
}

@Preview(name = "Desactualizado con error · Claro", widthDp = 360)
@Preview(name = "Desactualizado con error · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WeatherCardDesactualizadoPreview() = PreviewCard {
    WeatherCard(
        pronostico = pronosticoMuestra.copy(codigoWmo = 2, probabilidadPrecipitacion = null),
        actualizadoEnMillis = actualizadoMuestra,
        desactualizado = true,
        error = "No se pudo conectar con Open-Meteo",
        onReintentar = {},
    )
}

@Preview(name = "Cargando · Claro", widthDp = 360)
@Preview(name = "Cargando · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WeatherCardCargandoPreview() = PreviewCard { WeatherCard(pronostico = null, cargando = true) }

@Preview(name = "No disponible · Claro", widthDp = 360)
@Preview(name = "No disponible · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WeatherCardNoDisponiblePreview() = PreviewCard {
    WeatherCard(
        pronostico = null,
        mensajeNoDisponible = "Todavía no hay información meteorológica disponible para esta fecha.",
    )
}

@Preview(name = "Error · Claro", widthDp = 360)
@Preview(name = "Error · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun WeatherCardErrorPreview() = PreviewCard {
    WeatherCard(pronostico = null, error = "No se pudo conectar con Open-Meteo", onReintentar = {})
}
