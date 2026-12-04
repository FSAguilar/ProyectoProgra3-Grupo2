package com.example.vamospues.ui.screens.checkin

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.vamospues.Config
import com.example.vamospues.ui.components.AuroraBackground
import com.example.vamospues.ui.components.DemoEstadoSelector
import com.example.vamospues.ui.components.EstadoChip
import com.example.vamospues.ui.components.ExpressiveHeader
import com.example.vamospues.ui.components.PantallaCargando
import com.example.vamospues.ui.components.PantallaError
import com.example.vamospues.ui.theme.FullShape
import com.example.vamospues.ui.theme.MyApplicationTheme
import com.example.vamospues.ui.theme.honeyMistColors
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val TamanoTarjetaQr = 232.dp
private const val OpacidadSuperficieLight = 0.86f
private const val OpacidadSuperficieDark = 0.90f
private const val OpacidadFreshMorning = 0.92f
private const val OpacidadBotonValidando = 0.72f
private val formatoHora = DateTimeFormatter.ofPattern("HH:mm")
private val formatoFecha = DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es"))

private val etiquetasEstadosDemo = mapOf(
    "Organizador" to CheckInUiState.ORGANIZADOR,
    "Asistente" to CheckInUiState.ASISTENTE,
    "QR caducado" to CheckInUiState.QR_CADUCADO,
    "Validando GPS" to CheckInUiState.VALIDANDO_GPS,
    "Error GPS" to CheckInUiState.ERROR_GPS,
    "Fuera del área" to CheckInUiState.FUERA_DEL_AREA,
    "Asistencia confirmada" to CheckInUiState.ASISTENCIA_CONFIRMADA,
)

@Composable
fun CheckInScreen(
    lobbyId: String,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CheckInViewModel = viewModel(factory = CheckInViewModel.factory(LocalContext.current)),
) {
    LaunchedEffect(lobbyId) {
        viewModel.cargar(lobbyId)
    }

    val pantallaState by viewModel.uiState.collectAsStateWithLifecycle()

    CheckInScreen(
        state = pantallaState,
        onVolver = onVolver,
        onEscanear = viewModel::onEscanear,
        onValidarGps = viewModel::onValidarGps,
        onRenovarCodigo = viewModel::onRenovarCodigo,
        onReintentarQr = viewModel::reintentarQr,
        onReintentarLobby = viewModel::reintentarCargaLobby,
        modifier = modifier,
        selectorDemo = if (Config.MODO_DEMO && pantallaState.esModoDemo) {
            {
                DemoEstadoSelector(
                    estados = etiquetasEstadosDemo.keys.toList(),
                    estadoActual = etiquetasEstadosDemo.entries
                        .firstOrNull { it.value == pantallaState.state }
                        ?.key
                        ?: "Asistente",
                    onEstadoSelected = { etiqueta ->
                        viewModel.seleccionarEstadoDemo(etiquetasEstadosDemo.getValue(etiqueta))
                    },
                )
            }
        } else null,
    )
}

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
    tituloLobby: String? = null,
    fechaHoraLobby: LocalDateTime? = null,
    nombreLugar: String? = null,
    qrState: QrCheckInUiState = QrCheckInUiState.Inactivo,
    onReintentarQr: () -> Unit = {},
    esModoDemo: Boolean = Config.modoDemoEnUi(),
    mensajeFuncionPendiente: String? = null,
) {
    val hoy = fechaDemo ?: LocalDate.now()
    val infoLobby = CheckInLobbyInfo(
        id = lobbyId,
        titulo = tituloLobby?.takeIf { it.isNotBlank() } ?: "Encuentro $lobbyId",
        fechaHora = fechaHoraLobby ?: hoy.atTime(18, 0),
        nombreLugar = nombreLugar?.takeIf { it.isNotBlank() } ?: "Lugar del encuentro",
    )
    CheckInScreen(
        state = CheckInPantallaState(
            cargandoLobby = false,
            lobby = infoLobby,
            state = state,
            accesoPermitido = accesoPermitido,
            esOrganizador = state == CheckInUiState.ORGANIZADOR || state == CheckInUiState.QR_CADUCADO,
            qrState = qrState,
            segundosQr = segundosQr,
            esModoDemo = esModoDemo,
            mensajeFuncionPendiente = mensajeFuncionPendiente,
            fechaReferencia = hoy,
        ),
        onVolver = onVolver,
        onEscanear = onEscanear,
        onValidarGps = onValidarGps,
        onRenovarCodigo = onRenovarCodigo,
        onReintentarQr = onReintentarQr,
        selectorDemo = selectorDemo,
    )
}

@Composable
fun CheckInScreen(
    state: CheckInPantallaState,
    onVolver: () -> Unit,
    onEscanear: () -> Unit,
    onValidarGps: () -> Unit,
    onRenovarCodigo: () -> Unit,
    onReintentarQr: () -> Unit,
    modifier: Modifier = Modifier,
    onReintentarLobby: () -> Unit = {},
    selectorDemo: (@Composable () -> Unit)? = null,
) {
    Scaffold(
        modifier = modifier,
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
            when {
                state.cargandoLobby -> {
                    PantallaCargando(mensaje = "Cargando información del check-in...")
                }
                state.lobby == null -> {
                    val mensaje = state.errorLobby ?: "No se encontró el lobby."
                    if (state.errorLobby != null && state.errorLobby != "No se encontró el lobby.") {
                        PantallaError(
                            titulo = "No pudimos cargar el check-in",
                            mensaje = mensaje,
                            textoReintentar = "Reintentar",
                            onReintentarClick = onReintentarLobby,
                        )
                    } else {
                        Text(
                            text = mensaje,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                else -> {
                    ContextoLobby(state.lobby, state.fechaReferencia)
                    if (state.accesoPermitido) {
                        if (state.state != CheckInUiState.ASISTENCIA_CONFIRMADA) {
                            Spacer(Modifier.height(16.dp))
                            val etiquetaRol = if (
                                state.state == CheckInUiState.ORGANIZADOR ||
                                state.state == CheckInUiState.QR_CADUCADO
                            ) {
                                "ORGANIZADORA"
                            } else {
                                "ASISTENTE CONFIRMADA"
                            }
                            EstadoChip(text = etiquetaRol)
                        }
                        Spacer(Modifier.height(24.dp))
                        when (state.state) {
                            CheckInUiState.ASISTENCIA_CONFIRMADA ->
                                Confirmacion(
                                    titulo = state.lobby.titulo,
                                    esModoDemo = state.esModoDemo,
                                    mensajeAviso = state.mensajeFuncionPendiente,
                                    onVolver = onVolver,
                                )
                            CheckInUiState.ORGANIZADOR, CheckInUiState.QR_CADUCADO ->
                                VistaOrganizador(
                                    caducado = state.state == CheckInUiState.QR_CADUCADO,
                                    segundosQr = state.segundosQr,
                                    qrState = state.qrState,
                                    esModoDemo = state.esModoDemo,
                                    onRenovarCodigo = onRenovarCodigo,
                                    onReintentarQr = onReintentarQr,
                                )
                            else -> VistaAsistente(
                                state = state.state,
                                esModoDemo = state.esModoDemo,
                                mensajeFuncionPendiente = state.mensajeFuncionPendiente,
                                onEscanear = onEscanear,
                                onValidarGps = onValidarGps,
                            )
                        }
                        if (selectorDemo != null && state.esModoDemo) {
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
}

@Composable
private fun ContextoLobby(lobby: CheckInLobbyInfo, hoy: LocalDate) {
    val fecha = lobby.fechaHora
    val dia = if (fecha.toLocalDate() == hoy) "Hoy" else fecha.format(formatoFecha)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = lobby.titulo,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "$dia, ${fecha.format(formatoHora)} · ${lobby.nombreLugar}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun VistaOrganizador(
    caducado: Boolean,
    segundosQr: Int,
    qrState: QrCheckInUiState,
    esModoDemo: Boolean,
    onRenovarCodigo: () -> Unit,
    onReintentarQr: () -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    val qrSurface = MaterialTheme.honeyMistColors.qrSurface

    if (!esModoDemo) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            color = colores.surfaceContainerHigh,
            border = BorderStroke(1.dp, colores.outlineVariant),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.QrCodeScanner,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = colores.onSurfaceVariant,
                )
                Text(
                    text = "QR de check-in pendiente",
                    style = MaterialTheme.typography.titleMedium,
                    color = colores.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "La generación y validación en vivo de códigos QR aún no está disponible.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colores.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        return
    }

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
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when (qrState) {
                        QrCheckInUiState.Inactivo,
                        QrCheckInUiState.Cargando -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(36.dp),
                                    color = colores.primary,
                                )
                                Text(
                                    text = "Generando QR de demo...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colores.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                        is QrCheckInUiState.Error -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ErrorOutline,
                                    contentDescription = "Error al cargar QR",
                                    modifier = Modifier.size(32.dp),
                                    tint = colores.error,
                                )
                                Text(
                                    text = qrState.mensaje,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colores.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                                OutlinedButton(
                                    onClick = onReintentarQr,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    shape = FullShape,
                                ) {
                                    Text(text = "Reintentar", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                        is QrCheckInUiState.Listo -> {
                            Image(
                                bitmap = qrState.bitmap.asImageBitmap(),
                                contentDescription = "Código QR de demostración para check-in",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Fit,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        val tiempo = "%02d:%02d".format(Locale.ROOT, segundosQr / 60, segundosQr % 60)
        Text(
            text = if (caducado) {
                "El código de demo ya caducó"
            } else {
                "Demo local · Temporizador $tiempo"
            },
            modifier = if (caducado) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier,
            style = MaterialTheme.typography.titleMedium,
            color = colores.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "QR visual de demostración. La verificación y expiración en servidor aún no están activas.",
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
private fun VistaAsistente(
    state: CheckInUiState,
    esModoDemo: Boolean,
    mensajeFuncionPendiente: String?,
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

        if (mensajeFuncionPendiente != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite },
                shape = MaterialTheme.shapes.medium,
                color = colores.secondaryContainer,
                border = BorderStroke(1.dp, colores.outlineVariant),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Aviso",
                        tint = colores.onSecondaryContainer,
                    )
                    Text(
                        text = mensajeFuncionPendiente,
                        style = MaterialTheme.typography.bodySmall,
                        color = colores.onSecondaryContainer,
                    )
                }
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
                    text = if (!esModoDemo) {
                        "Validación por GPS y escáner QR pendiente (función aún no disponible)."
                    } else {
                        when (state) {
                            CheckInUiState.VALIDANDO_GPS -> "Comprobando tu distancia..."
                            CheckInUiState.ERROR_GPS -> "No se pudo obtener tu ubicación."
                            CheckInUiState.FUERA_DEL_AREA -> "Estás a 240 m · Fuera del área"
                            else -> "Simulación demo · Distancia objetivo: 100 m o menos"
                        }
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

        when {
            esModoDemo && state == CheckInUiState.VALIDANDO_GPS -> {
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
            esModoDemo && state == CheckInUiState.FUERA_DEL_AREA -> {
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
            esModoDemo && state == CheckInUiState.ERROR_GPS -> {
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
private fun Confirmacion(
    titulo: String,
    esModoDemo: Boolean,
    mensajeAviso: String?,
    onVolver: () -> Unit,
) {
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
            if (esModoDemo && mensajeAviso != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = mensajeAviso,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = colores.onSurfaceVariant,
                )
            }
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

private fun crearBitmapPreviewQr(): Bitmap {
    val tamano = 21
    val escala = 10
    val bitmap = Bitmap.createBitmap(tamano * escala, tamano * escala, Bitmap.Config.ARGB_8888)
    bitmap.eraseColor(AndroidColor.WHITE)
    for (y in 0 until tamano) {
        for (x in 0 until tamano) {
            val esBordeFinder = (x < 7 && y < 7) || (x >= tamano - 7 && y < 7) || (x < 7 && y >= tamano - 7)
            val esPatron = if (esBordeFinder) {
                val fx = if (x >= tamano - 7) x - (tamano - 7) else x
                val fy = if (y >= tamano - 7) y - (tamano - 7) else y
                fx == 0 || fx == 6 || fy == 0 || fy == 6 || (fx in 2..4 && fy in 2..4)
            } else {
                (x * 3 + y * 5) % 3 == 0
            }
            if (esPatron) {
                for (dy in 0 until escala) {
                    for (dx in 0 until escala) {
                        bitmap.setPixel(x * escala + dx, y * escala + dy, AndroidColor.BLACK)
                    }
                }
            }
        }
    }
    return bitmap
}

@Composable
private fun CheckInPreview(
    state: CheckInUiState,
    darkTheme: Boolean = false,
    esModoDemo: Boolean = true,
    qrState: QrCheckInUiState = if (state == CheckInUiState.ORGANIZADOR) {
        QrCheckInUiState.Listo(crearBitmapPreviewQr())
    } else {
        QrCheckInUiState.Inactivo
    },
    mensajePendiente: String? = null,
) {
    val fechaPreview = LocalDate.of(2026, 12, 4)
    val pantallaState = CheckInPantallaState(
        cargandoLobby = false,
        lobby = CheckInLobbyInfo(
            id = "lobby-preview",
            titulo = "Fútbol al caer la tarde",
            fechaHora = fechaPreview.atTime(19, 0),
            nombreLugar = "Cancha Los Pinos",
        ),
        state = state,
        accesoPermitido = true,
        esOrganizador = state == CheckInUiState.ORGANIZADOR || state == CheckInUiState.QR_CADUCADO,
        qrState = qrState,
        segundosQr = DURACION_QR_DEMO_SEGUNDOS,
        esModoDemo = esModoDemo,
        mensajeFuncionPendiente = mensajePendiente,
        fechaReferencia = fechaPreview,
    )
    MyApplicationTheme(darkTheme = darkTheme) {
        AuroraBackground(modifier = Modifier.fillMaxSize()) {
            CheckInScreen(
                state = pantallaState,
                onVolver = {},
                onEscanear = {},
                onValidarGps = {},
                onRenovarCodigo = {},
                onReintentarQr = {},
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

@Preview(name = "Organizador QR Cargando", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun OrganizadorCargandoQrPreview() = CheckInPreview(
    state = CheckInUiState.ORGANIZADOR,
    qrState = QrCheckInUiState.Cargando,
)

@Preview(name = "Organizador QR Error", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun OrganizadorErrorQrPreview() = CheckInPreview(
    state = CheckInUiState.ORGANIZADOR,
    qrState = QrCheckInUiState.Error("Error de conexión al generar el código QR."),
)

@Preview(name = "Asistente Claro", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun AsistenteClaroPreview() = CheckInPreview(CheckInUiState.ASISTENTE, darkTheme = false)

@Preview(name = "Asistente Oscuro", widthDp = 360, heightDp = 800, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AsistenteOscuroPreview() = CheckInPreview(CheckInUiState.ASISTENTE, darkTheme = true)

@Preview(name = "Asistente Normal Pendiente", widthDp = 360, heightDp = 800, showBackground = true)
@Composable
private fun AsistenteNormalPendientePreview() = CheckInPreview(
    state = CheckInUiState.ASISTENTE,
    esModoDemo = false,
    mensajePendiente = "El escaneo real de códigos QR aún no está disponible. No se registró asistencia.",
)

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
