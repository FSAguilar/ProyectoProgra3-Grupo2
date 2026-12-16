package com.upb.vamospues.ui.screens.reportar

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.upb.vamospues.ui.theme.FullShape
import com.upb.vamospues.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch

/**
 * Hoja modal para reportar un lobby. No es una ruta: la abre el menú del detalle.
 * El fondo queda bloqueado por el scrim y la hoja no se cierra mientras se envía.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportarLobbySheet(
    state: ReportarUiState,
    onMotivoChange: (MotivoReporte) -> Unit,
    onDetalleChange: (String) -> Unit,
    onEnviar: () -> Unit,
    onCerrar: () -> Unit,
    selectorDemo: (@Composable () -> Unit)? = null,
    tituloFormulario: String = "Reportar lobby",
) {
    val enviando by rememberUpdatedState(state.enviando)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { valor -> valor != SheetValue.Hidden || !enviando },
    )
    val scope = rememberCoroutineScope()

    ModalBottomSheet(
        onDismissRequest = { if (!enviando) onCerrar() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        scrimColor = MaterialTheme.colorScheme.scrim.copy(alpha = 0.24f),
        shape = MaterialTheme.shapes.large,
        dragHandle = { TiradorReporte() },
    ) {
        ReportarLobbyContenido(
            state = state,
            onMotivoChange = onMotivoChange,
            onDetalleChange = onDetalleChange,
            onEnviar = onEnviar,
            onCerrar = {
                scope.launch { sheetState.hide() }.invokeOnCompletion {
                    if (!sheetState.isVisible) onCerrar()
                }
            },
            selectorDemo = selectorDemo,
            tituloFormulario = tituloFormulario,
        )
    }
}

/** Contenido sin estado propio de la hoja; se usa también en las previews. */
@Composable
fun ReportarLobbyContenido(
    state: ReportarUiState,
    onMotivoChange: (MotivoReporte) -> Unit,
    onDetalleChange: (String) -> Unit,
    onEnviar: () -> Unit,
    onCerrar: () -> Unit,
    modifier: Modifier = Modifier,
    selectorDemo: (@Composable () -> Unit)? = null,
    tituloFormulario: String = "Reportar lobby",
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState()),
    ) {
        selectorDemo?.invoke()
        if (state.envio == EnvioReporte.ENVIADO) {
            ReporteEnviado(onCerrar)
        } else {
            FormularioReporte(state, onMotivoChange, onDetalleChange, onEnviar, tituloFormulario)
        }
    }
}

@Composable
private fun TiradorReporte() {
    Box(Modifier.fillMaxWidth().height(32.dp), contentAlignment = Alignment.TopCenter) {
        Spacer(
            Modifier.padding(top = 12.dp).width(32.dp).height(4.dp)
                .background(MaterialTheme.colorScheme.outline, FullShape),
        )
    }
}

@Composable
private fun FormularioReporte(
    state: ReportarUiState,
    onMotivoChange: (MotivoReporte) -> Unit,
    onDetalleChange: (String) -> Unit,
    onEnviar: () -> Unit,
    tituloFormulario: String,
) {
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)) {
        Text(
            text = tituloFormulario,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .semantics { heading() },
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Selecciona un motivo",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        Spacer(Modifier.height(8.dp))
        Column(Modifier.selectableGroup()) {
            MotivoReporte.entries.forEach { motivo ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .selectable(
                            selected = state.motivo == motivo,
                            enabled = !state.enviando,
                            role = Role.RadioButton,
                            onClick = { onMotivoChange(motivo) },
                        )
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = state.motivo == motivo,
                        onClick = null,
                        enabled = !state.enviando,
                        colors = RadioButtonDefaults.colors(
                            selectedColor = MaterialTheme.colorScheme.primary,
                            unselectedColor = MaterialTheme.colorScheme.primary,
                            disabledSelectedColor = MaterialTheme.colorScheme.primary,
                            disabledUnselectedColor = MaterialTheme.colorScheme.primary,
                        ),
                    )
                    Spacer(Modifier.width(16.dp))
                    Text(
                        text = motivo.texto,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Box {
            OutlinedTextField(
                value = state.detalle,
                onValueChange = onDetalleChange,
                enabled = !state.enviando,
                textStyle = MaterialTheme.typography.bodyMedium,
                placeholder = { Text("Describe qué ocurrió") },
                minLines = 2,
                shape = MaterialTheme.shapes.large,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Default,
                ),
                modifier = Modifier.padding(top = 8.dp).fillMaxWidth().heightIn(min = 80.dp)
                    .semantics { contentDescription = "Detalle (opcional)" },
            )
            Text(
                "Detalle (opcional)",
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(start = 8.dp)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 4.dp)
                    .clearAndSetSemantics {},
            )
        }
        Spacer(Modifier.height(16.dp))
        if (state.envio == EnvioReporte.ERROR) {
            Text(
                text = state.mensajeError ?: "No se envió. Conservamos tu selección.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
            Spacer(Modifier.height(16.dp))
        }
        if (state.enviando) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainer,
            )
            Spacer(Modifier.height(12.dp))
        }
        if (state.envio != EnvioReporte.ERROR && !state.enviando) Spacer(Modifier.height(32.dp))
        Button(
            onClick = onEnviar,
            shape = MaterialTheme.shapes.medium,
            enabled = state.puedeEnviar,
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = if (state.enviando) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                disabledContentColor = if (state.enviando) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text(
                text = when (state.envio) {
                    EnvioReporte.ENVIANDO -> "Enviando..."
                    EnvioReporte.ERROR -> "Reintentar envío"
                    else -> "Enviar reporte"
                },
                style = MaterialTheme.typography.labelLarge,
            )
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = "Tu reporte será revisado por moderación.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}

@Composable
private fun ReporteEnviado(onCerrar: () -> Unit) {
    Column(Modifier.padding(16.dp)) {
        Text(
            text = "Reporte enviado",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier
                .padding(horizontal = 8.dp)
                .semantics { heading() },
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 72.dp, bottom = 184.dp, start = 16.dp, end = 16.dp)
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Outlined.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(48.dp),
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text = "Gracias por avisarnos",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "El equipo de moderación revisará el contenido y tomará las medidas necesarias.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        Button(
            onClick = onCerrar,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) {
            Text("Cerrar", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(16.dp))
    }
}

// ---------- Previews ----------

@Composable
private fun PreviewReporte(state: ReportarUiState) {
    MyApplicationTheme {
        Surface(color = MaterialTheme.colorScheme.background, shape = MaterialTheme.shapes.large) {
            Column {
                TiradorReporte()
                ReportarLobbyContenido(
                    state = state,
                    onMotivoChange = {},
                    onDetalleChange = {},
                    onEnviar = {},
                    onCerrar = {},
                )
            }
        }
    }
}

@Preview(name = "Sin selección", widthDp = 360)
@Preview(name = "Sin selección · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ReporteSinSeleccionPreview() = PreviewReporte(ReportarUiState())

@Preview(name = "Motivo", widthDp = 360)
@Preview(name = "Motivo · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ReporteMotivoPreview() =
    PreviewReporte(ReportarUiState(motivo = MotivoReporte.ACTIVIDAD_PELIGROSA))

@Preview(name = "Enviando", widthDp = 360)
@Preview(name = "Enviando · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ReporteEnviandoPreview() = PreviewReporte(
    ReportarUiState(motivo = MotivoReporte.ACTIVIDAD_PELIGROSA, envio = EnvioReporte.ENVIANDO),
)

@Preview(name = "Enviado", widthDp = 360)
@Preview(name = "Enviado · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ReporteEnviadoPreview() = PreviewReporte(
    ReportarUiState(motivo = MotivoReporte.ACTIVIDAD_PELIGROSA, envio = EnvioReporte.ENVIADO),
)

@Preview(name = "Error", widthDp = 360)
@Preview(name = "Error · Oscuro", widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ReporteErrorPreview() = PreviewReporte(
    ReportarUiState(motivo = MotivoReporte.ACTIVIDAD_PELIGROSA, envio = EnvioReporte.ERROR),
)
