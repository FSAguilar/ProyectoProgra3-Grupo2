package com.example.vamospues.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.SportsVolleyball
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.vamospues.ui.theme.MyApplicationTheme
import com.example.vamospues.ui.theme.honeyMistColors

private const val OpacidadTarjetaLobby = 0.82f
private const val SeparadorDetalle = " · "

@Composable
fun LobbyCard(
    titulo: String,
    subtitulo: String,
    ubicacionTexto: String,
    cuposTexto: String,
    cuposProgress: Float,
    nivelTexto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colores = MaterialTheme.colorScheme
    val campos = subtitulo.split(SeparadorDetalle, limit = 2)
    val categoriaInicial = CategoriaTarjeta.entries.firstOrNull { it.coincide(campos.first()) }
    val categoria = categoriaInicial
        ?: CategoriaTarjeta.entries.firstOrNull { it.coincide(campos.last()) }
    val horario = if (categoriaInicial != null && campos.size == 2) {
        campos[1] + SeparadorDetalle + campos[0]
    } else {
        subtitulo
    }

    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colores.surface.copy(alpha = OpacidadTarjetaLobby),
        contentColor = colores.onSurface,
        border = BorderStroke(1.dp, colores.outlineVariant),
        shadowElevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (categoria != null) {
                    InsigniaCategoria(categoria)
                }
                Text(
                    text = nivelTexto,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = colores.onSurfaceVariant,
                )
            }
            Text(text = titulo, style = MaterialTheme.typography.titleLarge)
            DatoLobby(Icons.Outlined.Schedule, horario, compacto = true)
            DatoLobby(Icons.Outlined.LocationOn, ubicacionTexto)
            CupoIndicator(text = cuposTexto, progress = cuposProgress)
        }
    }
}

private enum class CategoriaTarjeta(val etiqueta: String, val icono: ImageVector) {
    Futbol("Fútbol", Icons.Outlined.SportsSoccer),
    Voley("Vóley", Icons.Outlined.SportsVolleyball),
    Cine("Cine", Icons.Outlined.Movie),
    Juegos("Juegos", Icons.Outlined.SportsEsports);

    fun coincide(texto: String): Boolean =
        etiqueta.equals(texto, ignoreCase = true) ||
            (this == Juegos && texto.equals("Juegos de mesa", ignoreCase = true))
}

@Composable
private fun InsigniaCategoria(categoria: CategoriaTarjeta) {
    val colores = MaterialTheme.colorScheme
    val extras = MaterialTheme.honeyMistColors
    val (fondo, contenido) = when (categoria) {
        CategoriaTarjeta.Futbol -> colores.tertiaryContainer to colores.onTertiaryContainer
        CategoriaTarjeta.Voley -> extras.accentBlue to extras.onAccentBlue
        CategoriaTarjeta.Cine -> colores.secondaryContainer to colores.onSecondaryContainer
        CategoriaTarjeta.Juegos -> colores.primaryContainer to colores.onPrimaryContainer
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = fondo,
        contentColor = contenido,
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(categoria.icono, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(categoria.etiqueta, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun DatoLobby(icono: ImageVector, texto: String, compacto: Boolean = false) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icono,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = texto,
            style = if (compacto) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Preview(name = "Claro", widthDp = 360, showBackground = true)
@Preview(name = "Oscuro", widthDp = 360, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun LobbyCardHoneyMistPreview() {
    MyApplicationTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LobbyCard(
                    titulo = "Fútbol al caer la tarde",
                    subtitulo = "Fútbol · Hoy, 19:00",
                    ubicacionTexto = "Cancha Los Pinos · 1,2 km",
                    cuposTexto = "Quedan 2 lugares · 8/10",
                    cuposProgress = 0.8f,
                    nivelTexto = "Principiante",
                    onClick = {},
                )
                LobbyCard(
                    titulo = "Partido entre amigos",
                    subtitulo = "Fútbol · Hoy, 19:00",
                    ubicacionTexto = "Polideportivo Norte · 3,4 km",
                    cuposTexto = "Quedan 4 lugares · 6/10",
                    cuposProgress = 0.6f,
                    nivelTexto = "Avanzado",
                    onClick = {},
                )
            }
        }
    }
}
