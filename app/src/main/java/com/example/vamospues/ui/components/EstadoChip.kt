package com.example.vamospues.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.vamospues.ui.theme.MyApplicationTheme

@Composable
fun EstadoChip(
    text: String,
    modifier: Modifier = Modifier,
    contentColor: Color = Color.Unspecified
) {
    val colores = MaterialTheme.colorScheme
    val estado = EstiloEstado.entries.firstOrNull { it.etiqueta.equals(text, ignoreCase = true) }
    val (fondo, contenido) = when (estado) {
        EstiloEstado.Activo, EstiloEstado.Aprobado ->
            colores.tertiaryContainer to colores.onTertiaryContainer
        EstiloEstado.Pendiente -> colores.secondaryContainer to colores.onSecondaryContainer
        EstiloEstado.Completo, EstiloEstado.Finalizado ->
            colores.surfaceContainer to colores.onSurfaceVariant
        EstiloEstado.Rechazado, EstiloEstado.Bloqueado ->
            colores.errorContainer to colores.onErrorContainer
        null -> colores.primaryContainer to colores.onPrimaryContainer
    }

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = fondo,
        contentColor = if (contentColor == Color.Unspecified) contenido else contentColor,
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (estado != null) {
                Icon(estado.icono, contentDescription = null, modifier = Modifier.size(16.dp))
            }
            Text(text = text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

private enum class EstiloEstado(val etiqueta: String, val icono: ImageVector) {
    Activo("Activo", Icons.Outlined.Check),
    Pendiente("Pendiente", Icons.Outlined.Schedule),
    Aprobado("Aprobado", Icons.Outlined.CheckCircle),
    Rechazado("Rechazado", Icons.Outlined.ErrorOutline),
    Completo("Completo", Icons.Outlined.Lock),
    Finalizado("Finalizado", Icons.Outlined.Check),
    Bloqueado("Bloqueado", Icons.Outlined.Lock),
}

@Preview(name = "Claro", widthDp = 328, showBackground = true)
@Preview(name = "Oscuro", widthDp = 328, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun EstadoChipPreview() {
    MyApplicationTheme {
        Surface {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                EstiloEstado.entries.forEach { estado ->
                    EstadoChip(text = estado.etiqueta)
                }
            }
        }
    }
}
