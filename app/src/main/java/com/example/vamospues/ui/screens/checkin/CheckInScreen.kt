package com.example.vamospues.ui.screens.checkin

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.vamospues.data.FakeData
import com.example.vamospues.model.Lobby
import com.example.vamospues.ui.components.AuroraBackground
import com.example.vamospues.ui.components.EstadoChip
import com.example.vamospues.ui.components.ExpressiveHeader
import com.example.vamospues.ui.theme.FullShape
import com.example.vamospues.ui.theme.MyApplicationTheme
import com.example.vamospues.ui.theme.honeyMistColors
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TamanoTarjetaQr = 232.dp
private const val OpacidadSuperficieLight = 0.86f
private const val OpacidadSuperficieDark = 0.90f
private const val OpacidadFreshMorning = 0.92f
private const val OpacidadBotonValidando = 0.72f
private val formatoHora = DateTimeFormatter.ofPattern("HH:mm")
private val formatoFecha = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es"))

// Matriz QR 21x21 determinista para demostración (sin librería externa)
private val MatrizQrDemo: List<String> = listOf(
    "111111101011001111111",
    "100000100100101000001",
    "101110101110101011101",
    "101110100011001011101",
    "101110101001101011101",
    "100000100110001000001",
    "111111101010101111111",
    "000000001101000000000",
    "110110110010110101101",
    "011001001101001010010",
    "101101101011010110101",
    "001010010100101001010",
    "110101101101101101110",
    "000000001010010010001",
    "111111100110101101011",
    "100000101001010010100",
    "101110101110101110111",
    "101110100101001001001",
    "101110101010110110110",
    "100000100101101001010",
    "111111101100101110101",
)

@Composable
fun CheckInScreen(
    lobbyId: String,
    state: CheckInUiState,
    segundosQr: Int,
    fechaDemo: LocalDate?,
    accesoPermitido: Boolean,
    onVolver: () -> Unit,
    onEscanear: () -> Unit,
    onValidarGps: () -> Unit,
    onRenovarCodigo: () -> Unit,
    selectorDemo: (@Composable () -> Unit)? = null,
) {
    val lobby = FakeData.lobbies.firstOrNull { it.id == lobbyId }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            ExpressiveHeader(
                titulo = "Check-in",
                onVolver = onVolver,
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            if (lobby == null) {
                Text(
                    text = "No se encontró el lobby.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            } else {
                ContextoLobby(lobby, fechaDemo ?: LocalDate.now())
                if (accesoPermitido) {
                    if (state != CheckInUiState.ASISTENCIA_CONFIRMADA) {
                        Spacer(Modifier.height(16.dp))
                        val etiquetaRol = if (
                            (state == CheckInUiState.ORGANIZADOR) || (state == CheckInUiState.QR_CADUCADO)
                        ) {
                            "ORGANIZADORA"
                        } else {
                            "ASISTENTE CONFIRMADA"
                        }
                        EstadoChip(text = etiquetaRol)
                    }
                    Spacer(Modifier.height(24.dp))
                    when (state) {
                        CheckInUiState.ASISTENCIA_CONFIRMADA ->
                            Confirmacion(lobby.titulo, onVolver)
                        CheckInUiState.ORGANIZADOR, CheckInUiState.QR_CADUCADO ->
                            VistaOrganizador(
                                caducado = state == CheckInUiState.QR_CADUCADO,
                                segundosQr = segundosQr,
                                onRenovarCodigo = onRenovarCodigo,
                            )
                        else -> VistaAsistente(
                            state = state,
                            onEscanear = onEscanear,
                            onValidarGps = onValidarGps,
                        )
                    }
                    if (selectorDemo != null) {
                        Spacer(Modifier.height(32.dp))
                        selectorDemo()
                    }
                } else {
                    Spacer(Modifier.height(24.dp))
                    Text(
                        text = "El check-in está disponible el día del evento para personas confirmadas.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ContextoLobby(lobby: Lobby, hoy: LocalDate) {
    val fecha = lobby.fechaHora
    val dia = if (fecha.toLocalDate() == hoy) "Hoy" else fecha.format(formatoFecha)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = lobby.titulo,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "$dia, ${fecha.format(formatoHora)} · ${lobby.ubicacion.nombreLugar}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun VistaOrganizador(
    caducado: Boolean,
    segundosQr: Int,
    onRenovarCodigo: () -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    val qrSurface = MaterialTheme.honeyMistColors.qrSurface
    val qrInk = MaterialTheme.honeyMistColors.qrInk

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (caducado) {
            Surface(
                modifier = Modifier.size(TamanoTarjetaQr),
                shape = MaterialTheme.shapes.large,
                color = colores.surfaceContainerHigh,
                border = BorderStroke(1.dp, colores.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AccessTime,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = colores.onSurfaceVariant,
                    )
                    Text(
                        text = "Código caducado",
                        style = MaterialTheme.typography.labelLarge,
                        color = colores.onSurfaceVariant,
                    )
                }
            }
        } else {
            Surface(
                modifier = Modifier.size(TamanoTarjetaQr),
                shape = MaterialTheme.shapes.large,
                color = qrSurface,
                shadowElevation = 4.dp,
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(20.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CodigoQrDemo(
                        inkColor = qrInk,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        val tiempo = "%02d:%02d".format(Locale.ROOT, segundosQr / 60, segundosQr % 60)
        Text(
            text = if (caducado) "El código ya no es válido" else "Válido durante $tiempo",
            modifier = if (caducado) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
            style = MaterialTheme.typography.titleMedium,
            color = colores.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Muestra este código a las personas confirmadas al llegar al encuentro.",
            modifier = Modifier.padding(horizontal = 24.dp),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = colores.onSurfaceVariant,
        )
        if (caducado) {
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onRenovarCodigo,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = FullShape,
            ) {
                Text(text = "Renovar código", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun CodigoQrDemo(
    inkColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val filas = MatrizQrDemo.size
        val columnas = MatrizQrDemo.first().length
        val tamanoCelda = minOf(size.width / columnas, size.height / filas)
        val offsetX = (size.width - tamanoCelda * columnas) / 2f
        val offsetY = (size.height - tamanoCelda * filas) / 2f

        for (fila in 0 until filas) {
            val linea = MatrizQrDemo[fila]
            for (col in 0 until columnas) {
                if (linea[col] == '1') {
                    drawRect(
                        color = inkColor,
                        topLeft = Offset(offsetX + col * tamanoCelda, offsetY + fila * tamanoCelda),
                        size = Size(tamanoCelda + 0.5f, tamanoCelda + 0.5f),
                    )
                }
            }
        }
    }
}

@Composable
private fun VistaAsistente(
    state: CheckInUiState,
    onEscanear: () -> Unit,
    onValidarGps: () -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    val esOscuro = colores.surface.luminance() < 0.5f
    val opacidadSuperficie = if (esOscuro) OpacidadSuperficieDark else OpacidadSuperficieLight

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FreshMorningCard {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = colores.onTertiaryContainer,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Confirma tu llegada",
                    style = MaterialTheme.typography.headlineSmall,
                    color = colores.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Cada encuentro cuenta.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colores.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Button(
            onClick = onEscanear,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = FullShape,
        ) {
            Text(text = "Escanear QR", style = MaterialTheme.typography.labelLarge)
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = colores.surface.copy(alpha = opacidadSuperficie),
            border = BorderStroke(1.dp, colores.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MyLocation,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = colores.primary,
                    )
                    Text(
                        text = "O valida tu ubicación",
                        style = MaterialTheme.typography.titleMedium,
                        color = colores.onSurface,
                    )
                }
                Text(
                    text = when (state) {
                        CheckInUiState.VALIDANDO_GPS -> "Comprobando tu distancia..."
                        CheckInUiState.ERROR_GPS -> "No se pudo obtener tu ubicación."
                        CheckInUiState.FUERA_DEL_AREA -> "Estás a 240 m · Fuera del área"
                        else -> "Estás a 35 m · Cerca del encuentro"
                    },
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colores.onSurfaceVariant,
                )
                Text(
                    text = "Distancia necesaria: 100 m o menos",
                    style = MaterialTheme.typography.labelSmall,
                    color = colores.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        when (state) {
            CheckInUiState.VALIDANDO_GPS -> {
                Button(
                    onClick = onValidarGps,
                    enabled = false,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = FullShape,
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = colores.primary.copy(alpha = OpacidadBotonValidando),
                        disabledContentColor = colores.onPrimary,
                    ),
                ) {
                    Text(text = "Validando...", style = MaterialTheme.typography.labelLarge)
                }
            }
            CheckInUiState.FUERA_DEL_AREA -> {
                OutlinedButton(
                    onClick = onValidarGps,
                    enabled = false,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = FullShape,
                    border = BorderStroke(1.dp, colores.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(
                        disabledContainerColor = colores.surfaceContainerHigh.copy(alpha = 0.5f),
                        disabledContentColor = colores.onSurfaceVariant,
                    ),
                ) {
                    Text(text = "Validar por GPS", style = MaterialTheme.typography.labelLarge)
                }
            }
            CheckInUiState.ERROR_GPS -> {
                OutlinedButton(
                    onClick = onValidarGps,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = FullShape,
                    border = BorderStroke(1.dp, colores.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colores.surface.copy(alpha = opacidadSuperficie),
                        contentColor = colores.primary,
                    ),
                ) {
                    Text(text = "Reintentar GPS", style = MaterialTheme.typography.labelLarge)
                }
            }
            else -> {
                OutlinedButton(
                    onClick = onValidarGps,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = FullShape,
                    border = BorderStroke(1.dp, colores.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colores.surface.copy(alpha = opacidadSuperficie),
                        contentColor = colores.primary,
                    ),
                ) {
                    Text(text = "Validar por GPS", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun Confirmacion(titulo: String, onVolver: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    FreshMorningCard {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Outlined.CheckCircleOutline,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = colores.onTertiaryContainer,
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "¡Llegada confirmada!",
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                color = colores.onSurface,
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Tu asistencia a $titulo quedó registrada.",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = colores.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onVolver,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = FullShape,
            ) {
                Text(text = "Volver al lobby", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun FreshMorningCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    val freshMorningBrush = Brush.linearGradient(
        colors = listOf(
            colores.secondaryContainer.copy(alpha = OpacidadFreshMorning),
            colores.tertiaryContainer.copy(alpha = OpacidadFreshMorning),
        ),
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        border = BorderStroke(1.dp, colores.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(freshMorningBrush)
                .padding(horizontal = 24.dp, vertical = 32.dp),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
    }
}

@Composable
private fun CheckInPreview(state: CheckInUiState, darkTheme: Boolean = false) {
    MyApplicationTheme(darkTheme = darkTheme) {
        AuroraBackground(modifier = Modifier.fillMaxSize()) {
            CheckInScreen(
                lobbyId = "lobby-1",
                state = state,
                segundosQr = 102,
                fechaDemo = LocalDate.of(2026, 12, 4),
                accesoPermitido = true,
                onVolver = {},
                onEscanear = {},
                onValidarGps = {},
                onRenovarCodigo = {},
            )
        }
    }
}

@Preview(name = "Organizador Claro", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun OrganizadorClaroPreview() = CheckInPreview(CheckInUiState.ORGANIZADOR, darkTheme = false)

@Preview(name = "Organizador Oscuro", widthDp = 360, heightDp = 800, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OrganizadorOscuroPreview() = CheckInPreview(CheckInUiState.ORGANIZADOR, darkTheme = true)

@Preview(name = "Asistente Claro", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun AsistenteClaroPreview() = CheckInPreview(CheckInUiState.ASISTENTE, darkTheme = false)

@Preview(name = "Asistente Oscuro", widthDp = 360, heightDp = 800, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AsistenteOscuroPreview() = CheckInPreview(CheckInUiState.ASISTENTE, darkTheme = true)

@Preview(name = "QR Caducado Claro", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun QrCaducadoClaroPreview() = CheckInPreview(CheckInUiState.QR_CADUCADO, darkTheme = false)

@Preview(name = "QR Caducado Oscuro", widthDp = 360, heightDp = 800, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun QrCaducadoOscuroPreview() = CheckInPreview(CheckInUiState.QR_CADUCADO, darkTheme = true)

@Preview(name = "Validando GPS Claro", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun ValidandoGpsClaroPreview() = CheckInPreview(CheckInUiState.VALIDANDO_GPS, darkTheme = false)

@Preview(name = "Validando GPS Oscuro", widthDp = 360, heightDp = 800, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ValidandoGpsOscuroPreview() = CheckInPreview(CheckInUiState.VALIDANDO_GPS, darkTheme = true)

@Preview(name = "Error GPS Claro", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun ErrorGpsClaroPreview() = CheckInPreview(CheckInUiState.ERROR_GPS, darkTheme = false)

@Preview(name = "Error GPS Oscuro", widthDp = 360, heightDp = 800, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ErrorGpsOscuroPreview() = CheckInPreview(CheckInUiState.ERROR_GPS, darkTheme = true)

@Preview(name = "Fuera del Área Claro", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun FueraDelAreaClaroPreview() = CheckInPreview(CheckInUiState.FUERA_DEL_AREA, darkTheme = false)

@Preview(name = "Fuera del Área Oscuro", widthDp = 360, heightDp = 800, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FueraDelAreaOscuroPreview() = CheckInPreview(CheckInUiState.FUERA_DEL_AREA, darkTheme = true)

@Preview(name = "Asistencia Confirmada Claro", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun AsistenciaConfirmadaClaroPreview() = CheckInPreview(CheckInUiState.ASISTENCIA_CONFIRMADA, darkTheme = false)

@Preview(name = "Asistencia Confirmada Oscuro", widthDp = 360, heightDp = 800, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AsistenciaConfirmadaOscuroPreview() = CheckInPreview(CheckInUiState.ASISTENCIA_CONFIRMADA, darkTheme = true)
