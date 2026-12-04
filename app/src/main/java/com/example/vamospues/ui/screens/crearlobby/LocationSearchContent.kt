package com.example.vamospues.ui.screens.crearlobby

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
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import com.example.vamospues.data.LocationRepository
import com.example.vamospues.model.LocationSearchResult

private const val BuscaLugar = "Busca un lugar público por nombre o dirección."
private const val SinResultados = "No se encontraron lugares."
private const val ResultadosGuardados = "Mostrando resultados guardados."
private const val ResultadosDesactualizados = "Mostrando resultados guardados que podrían estar desactualizados."
private const val Reintentar = "Reintentar"
private const val CreditoGeoapify = "Geoapify"
private const val CreditoOpenStreetMap = "© OpenStreetMap contributors"

@Composable
fun LocationSearchContent(
    state: LocationUiState,
    onSeleccionar: (LocationSearchResult) -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colores = MaterialTheme.colorScheme
    val estilo = MaterialTheme.typography.bodySmall
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.seleccionada == null && state.texto.trim().length < MINIMO_BUSQUEDA) {
            Text(BuscaLugar, style = estilo)
        }
        if (state.cargando) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        if (state.resultados.isNotEmpty() && state.datosLocales) {
            when {
                state.desactualizados -> Text(ResultadosDesactualizados, style = estilo)
                state.avisoRemoto != null -> Text(ResultadosGuardados, style = estilo)
            }
        }
        state.errorLocal?.let { Text(it, color = colores.error, style = estilo) }
        state.avisoRemoto?.let { Text(it, color = colores.onSurfaceVariant, style = estilo) }
        if (state.errorLocal != null || state.avisoRemoto != null) {
            TextButton(onClick = onReintentar, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(Reintentar)
            }
        }
        if (state.consultaCompletada && !state.cargando && state.resultados.isEmpty() &&
            state.errorLocal == null && state.avisoRemoto == null
        ) {
            Text(SinResultados, style = estilo)
        }
        val links = TextLinkStyles(
            style = SpanStyle(color = colores.primary, textDecoration = TextDecoration.Underline),
        )
        state.resultados.forEach { resultado ->
            key(resultado.identidadEnLista()) {
                val ubicacion = resultado.ubicacion
                Surface(
                    onClick = { onSeleccionar(resultado) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    color = colores.surface,
                    shape = MaterialTheme.shapes.medium,
                ) {
                    Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(ubicacion.nombreLugar.ifBlank { ubicacion.direccion }, style = MaterialTheme.typography.bodyLarge)
                        if (ubicacion.direccion != ubicacion.nombreLugar && ubicacion.direccion.isNotBlank()) {
                            Text(ubicacion.direccion, style = estilo)
                        }
                        val fuente = resultado.attribution
                        fuente?.text?.takeUnless { it == CreditoOpenStreetMap }?.let { texto ->
                            Text(
                                text = buildAnnotatedString {
                                    val url = fuente.url?.takeIf { it.startsWith("https://") }
                                    if (url == null) append(texto)
                                    else withLink(LinkAnnotation.Url(url, links)) { append(texto) }
                                },
                                style = estilo,
                            )
                        }
                    }
                }
            }
        }
        if (state.resultados.isNotEmpty() || state.seleccionada != null) {
            Text(
                text = buildAnnotatedString {
                    withLink(LinkAnnotation.Url(LocationRepository.GEOAPIFY_ATTRIBUTION_URL, links)) {
                        append(CreditoGeoapify)
                    }
                    append(" · ")
                    withLink(LinkAnnotation.Url(LocationRepository.OPENSTREETMAP_ATTRIBUTION_URL, links)) {
                        append(CreditoOpenStreetMap)
                    }
                    val fuente = state.atribucionSeleccionada
                    fuente?.text?.takeUnless { it == CreditoOpenStreetMap }?.let { texto ->
                        append(" · ")
                        val url = fuente.url?.takeIf { it.startsWith("https://") }
                        if (url == null) append(texto)
                        else withLink(LinkAnnotation.Url(url, links)) { append(texto) }
                    }
                },
                style = estilo,
            )
        }
    }
}

private fun LocationSearchResult.identidadEnLista(): Any = placeId ?: listOf(
    ubicacion.latitud + 0.0, ubicacion.longitud + 0.0, ubicacion.direccion, name, city, attribution,
)
