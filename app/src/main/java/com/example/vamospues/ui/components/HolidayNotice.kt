package com.example.vamospues.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.vamospues.model.Feriado
import com.example.vamospues.ui.screens.crearlobby.CalendarUiState
import com.example.vamospues.ui.screens.crearlobby.EstadoCacheCalendario
import com.example.vamospues.ui.theme.MyApplicationTheme
import java.time.LocalDate

private const val Consultando = "Consultando feriados"
private const val Guardados = "Mostrando información guardada."
private const val Desactualizados = "La información guardada puede estar desactualizada."
private const val Reintentar = "Reintentar"
private const val Credito = "Powered by Calendarific"
private const val UrlCalendarific = "https://calendarific.com/"

@Composable
fun HolidayNotice(
    state: CalendarUiState,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mensaje = state.errorLocal ?: state.avisoRemoto
    if (state.fechaSeleccionada == null || (state.feriados.isEmpty() && !state.cargando && mensaje == null)) return

    val colores = MaterialTheme.colorScheme
    val tipografia = MaterialTheme.typography
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colores.surfaceContainer,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.cargando) {
                Text(Consultando, style = tipografia.labelMedium)
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            state.feriados.forEach { feriado ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(feriado.nombre, style = tipografia.titleSmall)
                    feriado.descripcion?.takeIf(String::isNotBlank)?.let {
                        Text(it, style = tipografia.bodyMedium)
                    }
                    if (feriado.categorias.isNotEmpty()) {
                        Text(feriado.categorias.joinToString(" · "), style = tipografia.bodySmall)
                    }
                }
            }
            when (state.estadoCache) {
                EstadoCacheCalendario.VIGENTE -> if (state.cargando || mensaje != null) {
                    Text(Guardados, style = tipografia.bodySmall)
                }
                EstadoCacheCalendario.DESACTUALIZADA -> Text(Desactualizados, style = tipografia.bodySmall)
                EstadoCacheCalendario.SIN_CONSULTA -> Unit
            }
            if (mensaje != null) {
                Text(mensaje, style = tipografia.bodySmall, color = colores.onSurfaceVariant)
                TextButton(onClick = onReintentar, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(Reintentar)
                }
            }
            if (state.feriados.isNotEmpty()) {
                Text(
                    text = buildAnnotatedString {
                        val estilo = SpanStyle(color = colores.primary, textDecoration = TextDecoration.Underline)
                        withLink(LinkAnnotation.Url(UrlCalendarific, TextLinkStyles(style = estilo))) {
                            append(Credito)
                        }
                    },
                    style = tipografia.labelSmall,
                )
            }
        }
    }
}

private val fechaDemo = LocalDate.of(2026, 8, 6)
private val feriadoDemo = Feriado(
    "Día de la Independencia", fechaDemo, "Conmemoración de la independencia de Bolivia.",
    "BO", listOf("Feriado nacional"), fechaDemo.year,
)

@Preview(name = "Feriado")
@Preview(name = "Feriado oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HolidayNoticePreview() {
    MyApplicationTheme {
        HolidayNotice(
            CalendarUiState(fechaSeleccionada = fechaDemo, feriados = listOf(feriadoDemo)),
            onReintentar = {},
        )
    }
}

@Preview(name = "Cargando")
@Composable
private fun HolidayNoticeCargandoPreview() {
    MyApplicationTheme {
        HolidayNotice(CalendarUiState(fechaSeleccionada = fechaDemo, cargando = true), onReintentar = {})
    }
}

@Preview(name = "Caché desactualizada")
@Composable
private fun HolidayNoticeCachePreview() {
    MyApplicationTheme {
        HolidayNotice(
            CalendarUiState(
                fechaSeleccionada = fechaDemo,
                feriados = listOf(feriadoDemo),
                estadoCache = EstadoCacheCalendario.DESACTUALIZADA,
                avisoRemoto = "No se pudo conectar con Calendarific",
            ),
            onReintentar = {},
        )
    }
}

@Preview(name = "Error local")
@Composable
private fun HolidayNoticeErrorPreview() {
    MyApplicationTheme {
        HolidayNotice(
            CalendarUiState(fechaSeleccionada = fechaDemo, errorLocal = "No se pudo acceder a los feriados guardados."),
            onReintentar = {},
        )
    }
}
