package com.example.vamospues.ui.screens.admin

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.vamospues.data.FakeData
import com.example.vamospues.model.Administrador
import com.example.vamospues.model.Lobby
import com.example.vamospues.model.Reporte
import com.example.vamospues.model.Usuario
import com.example.vamospues.model.enums.AccionModeracion
import com.example.vamospues.model.enums.EstadoReporte
import com.example.vamospues.model.moderacion.Filtro
import com.example.vamospues.model.moderacion.FiltroIA
import com.example.vamospues.model.moderacion.FiltroPalabrasProhibidas
import com.example.vamospues.model.moderacion.FiltroRevisionHumana
import com.example.vamospues.ui.components.AuroraBackground
import com.example.vamospues.ui.components.EstadoChip
import com.example.vamospues.ui.components.EstadoVacioCard
import com.example.vamospues.ui.components.ExpressiveHeader
import com.example.vamospues.ui.theme.FullShape
import com.example.vamospues.ui.theme.MyApplicationTheme
import java.time.format.DateTimeFormatter
import java.util.Locale

private val formatoFecha = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.forLanguageTag("es"))
private val altoBoton = 48.dp
private val AltoEsqueleto = 120.dp
private const val OpacidadTabBar = 0.72f
private const val OpacidadEsqueleto = 0.65f

@Composable
fun AdminScreen(
    state: AdminUiState,
    administrador: Administrador,
    tab: AdminTab,
    vista: AdminVista,
    estadosReportes: Map<String, EstadoReporte>,
    filtrosActivos: Map<String, Boolean>,
    palabras: String,
    palabrasModificadas: Boolean,
    motivoRechazo: String,
    onTabSelected: (AdminTab) -> Unit,
    onBack: () -> Unit,
    onReporteSelected: (String) -> Unit,
    onAccionReporte: (String, AccionModeracion) -> Unit,
    onAprobarLobby: (String) -> Unit,
    onRechazarLobby: (String) -> Unit,
    onMotivoRechazoChange: (String) -> Unit,
    onConfirmarRechazo: (String) -> Unit,
    onCancelarRechazo: () -> Unit,
    onFiltroActivoChange: (String, Boolean) -> Unit,
    onPalabrasChange: (String) -> Unit,
    onGuardarPalabras: () -> Unit,
    onReintentar: () -> Unit,
    selectorDemo: (@Composable () -> Unit)? = null,
) {
    val colores = MaterialTheme.colorScheme
    val titulo = if (vista is AdminVista.DetalleReporte) "Detalle del reporte" else "Administración"

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            ExpressiveHeader(
                titulo = titulo,
                onVolver = onBack,
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            PrimaryTabRow(
                selectedTabIndex = tab.ordinal,
                containerColor = colores.surface.copy(alpha = OpacidadTabBar),
                contentColor = colores.primary,
            ) {
                AdminTab.entries.forEach { opcion ->
                    val seleccionado = opcion == tab
                    Tab(
                        selected = seleccionado,
                        onClick = { onTabSelected(opcion) },
                        modifier = Modifier.heightIn(min = altoBoton),
                        selectedContentColor = colores.primary,
                        unselectedContentColor = colores.onSurfaceVariant,
                        text = {
                            Text(
                                text = opcion.etiqueta,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (state) {
                    AdminUiState.Cargando -> AdminCargando()
                    AdminUiState.Error -> AdminError(onReintentar)
                    is AdminUiState.Contenido -> when (vista) {
                        AdminVista.Panel -> PanelAdmin(
                            state = state,
                            tab = tab,
                            estadosReportes = estadosReportes,
                            filtrosActivos = filtrosActivos,
                            palabras = palabras,
                            palabrasModificadas = palabrasModificadas,
                            onReporteSelected = onReporteSelected,
                            onAprobarLobby = onAprobarLobby,
                            onRechazarLobby = onRechazarLobby,
                            onFiltroActivoChange = onFiltroActivoChange,
                            onPalabrasChange = onPalabrasChange,
                            onGuardarPalabras = onGuardarPalabras,
                        )
                        is AdminVista.DetalleReporte -> {
                            val reporte = state.reportes.firstOrNull { it.id == vista.reporteId }
                            if (reporte == null) AdminElementoNoDisponible("El reporte ya no está disponible.")
                            else DetalleReporte(
                                reporte = reporte,
                                administrador = administrador,
                                estado = estadosReportes[reporte.id] ?: reporte.estado,
                                onAccion = { onAccionReporte(reporte.id, it) },
                            )
                        }
                        is AdminVista.RechazoLobby -> {
                            val lobby = state.lobbiesPendientes.firstOrNull { it.id == vista.lobbyId }
                            if (lobby == null) AdminElementoNoDisponible("El lobby ya no está disponible.")
                            else RechazarPublicacion(
                                lobby = lobby,
                                motivo = motivoRechazo,
                                onMotivoChange = onMotivoRechazoChange,
                                onConfirmar = { onConfirmarRechazo(lobby.id) },
                                onCancelar = onCancelarRechazo,
                            )
                        }
                    }
                }
            }
            selectorDemo?.invoke()
        }
    }
}

@Composable
private fun PanelAdmin(
    state: AdminUiState.Contenido,
    tab: AdminTab,
    estadosReportes: Map<String, EstadoReporte>,
    filtrosActivos: Map<String, Boolean>,
    palabras: String,
    palabrasModificadas: Boolean,
    onReporteSelected: (String) -> Unit,
    onAprobarLobby: (String) -> Unit,
    onRechazarLobby: (String) -> Unit,
    onFiltroActivoChange: (String, Boolean) -> Unit,
    onPalabrasChange: (String) -> Unit,
    onGuardarPalabras: () -> Unit,
) {
    when (tab) {
        AdminTab.REPORTES -> ReportesPanel(state.reportes, estadosReportes, onReporteSelected)
        AdminTab.REVISION -> RevisionPanel(state.lobbiesPendientes, onAprobarLobby, onRechazarLobby)
        AdminTab.FILTROS -> FiltrosPanel(
            state.filtros,
            filtrosActivos,
            palabras,
            palabrasModificadas,
            onFiltroActivoChange,
            onPalabrasChange,
            onGuardarPalabras,
        )
    }
}

@Composable
private fun ReportesPanel(
    reportes: List<Reporte>,
    estadosReportes: Map<String, EstadoReporte>,
    onReporteSelected: (String) -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    if (reportes.isEmpty()) {
        AdminVacio("Sin reportes pendientes", "No hay contenido pendiente en esta pestaña.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Reportes de la comunidad",
                style = MaterialTheme.typography.titleMedium,
                color = colores.onSurface,
            )
        }
        items(reportes, key = { it.id }) { reporte ->
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { onReporteSelected(reporte.id) },
                shape = MaterialTheme.shapes.large,
                color = colores.surface,
                border = BorderStroke(1.dp, colores.outlineVariant.copy(alpha = 0.5f)),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = tituloReportado(reporte),
                        style = MaterialTheme.typography.titleMedium,
                        color = colores.onSurface,
                    )
                    Text(
                        text = reporte.motivo,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colores.onSurfaceVariant,
                    )
                    EstadoChip(textoEstado(estadosReportes[reporte.id] ?: reporte.estado))
                }
            }
        }
    }
}

@Composable
private fun DetalleReporte(
    reporte: Reporte,
    administrador: Administrador,
    estado: EstadoReporte,
    onAccion: (AccionModeracion) -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item { EstadoChip(textoEstado(estado)) }
        item {
            Text(
                text = tituloReportado(reporte),
                style = MaterialTheme.typography.headlineSmall,
                color = colores.onSurface,
            )
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = colores.surface,
                border = BorderStroke(1.dp, colores.outlineVariant.copy(alpha = 0.5f)),
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Motivo: ${reporte.motivo}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colores.onSurface,
                    )
                    Text(
                        text = "Fecha: ${reporte.fecha.format(formatoFecha)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colores.onSurfaceVariant,
                    )
                    Text(
                        text = "Revisión a cargo de ${administrador.nombre}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colores.onSurfaceVariant,
                    )
                }
            }
        }
        item {
            Text(
                text = "Acciones de moderación",
                style = MaterialTheme.typography.titleMedium,
                color = colores.onSurface,
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { onAccion(AccionModeracion.DESCARTAR) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = altoBoton),
                    shape = FullShape,
                ) {
                    Text(text = "Descartar", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = { onAccion(AccionModeracion.ADVERTIR) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = altoBoton),
                    shape = FullShape,
                    border = BorderStroke(1.dp, colores.outline),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = colores.surface.copy(alpha = 0.85f),
                        contentColor = colores.primary,
                    ),
                ) {
                    Text(text = "Advertir", style = MaterialTheme.typography.labelLarge)
                }
                AccionDestructivaButton("Suspender") { onAccion(AccionModeracion.SUSPENDER) }
                AccionDestructivaButton("Banear") { onAccion(AccionModeracion.BANEAR) }
                AccionDestructivaButton("Eliminar contenido") {
                    onAccion(AccionModeracion.ELIMINAR_CONTENIDO)
                }
            }
        }
        item {
            Text(
                text = "Las medidas actualizan esta demostración sin modificar el dominio.",
                style = MaterialTheme.typography.labelSmall,
                color = colores.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AccionDestructivaButton(texto: String, onClick: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = altoBoton),
        shape = FullShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = colores.errorContainer,
            contentColor = colores.onErrorContainer,
        ),
    ) {
        Text(text = texto, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun RevisionPanel(
    lobbies: List<Lobby>,
    onAprobar: (String) -> Unit,
    onRechazar: (String) -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    if (lobbies.isEmpty()) {
        AdminVacio("Sin publicaciones pendientes", "No hay lobbies esperando revisión humana.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "Esperan revisión humana",
                style = MaterialTheme.typography.titleMedium,
                color = colores.onSurface,
            )
        }
        items(lobbies, key = { it.id }) { lobby ->
            val analisis = lobby.historialAnalisis.last()
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = colores.surface,
                border = BorderStroke(1.dp, colores.outlineVariant.copy(alpha = 0.5f)),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = lobby.titulo,
                        style = MaterialTheme.typography.titleMedium,
                        color = colores.onSurface,
                    )
                    Text(
                        text = "${lobby.organizador.nombre} · ${lobby.fechaHora.format(formatoFecha)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colores.onSurfaceVariant,
                    )
                    EstadoChip("Riesgo ${nivelRiesgo(analisis.nivelRiesgo)} · IA")
                    Text(
                        text = "Pendiente de evaluación humana.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colores.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { onAprobar(lobby.id) },
                            modifier = Modifier.weight(1f).heightIn(min = altoBoton),
                            shape = FullShape,
                        ) {
                            Text(text = "Aprobar", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = { onRechazar(lobby.id) },
                            modifier = Modifier.weight(1f).heightIn(min = altoBoton),
                            shape = FullShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colores.errorContainer,
                                contentColor = colores.onErrorContainer,
                            ),
                        ) {
                            Text(text = "Rechazar", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RechazarPublicacion(
    lobby: Lobby,
    motivo: String,
    onMotivoChange: (String) -> Unit,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Text(
                text = "Rechazar publicación",
                style = MaterialTheme.typography.headlineSmall,
                color = colores.onSurface,
            )
        }
        item {
            Text(
                text = lobby.titulo,
                style = MaterialTheme.typography.titleMedium,
                color = colores.onSurface,
            )
        }
        item {
            Text(
                text = "La persona organizadora recibirá este motivo. Sé claro y específico.",
                style = MaterialTheme.typography.bodyMedium,
                color = colores.onSurfaceVariant,
            )
        }
        item {
            OutlinedTextField(
                value = motivo,
                onValueChange = onMotivoChange,
                modifier = Modifier.fillMaxWidth().heightIn(min = 144.dp),
                shape = MaterialTheme.shapes.medium,
                label = { Text("Motivo obligatorio") },
                supportingText = {
                    if (motivo.isBlank()) Text("Escribe un motivo antes de rechazar.")
                },
                isError = motivo.isBlank(),
                minLines = 5,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colores.surface,
                    unfocusedContainerColor = colores.surface,
                    errorContainerColor = colores.surface,
                ),
            )
        }
        item { Spacer(Modifier.height(16.dp)) }
        item {
            Button(
                onClick = onConfirmar,
                enabled = motivo.isNotBlank(),
                modifier = Modifier.fillMaxWidth().heightIn(min = altoBoton),
                shape = FullShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colores.errorContainer,
                    contentColor = colores.onErrorContainer,
                    disabledContainerColor = colores.surfaceContainerHigh,
                    disabledContentColor = colores.onSurfaceVariant,
                ),
            ) {
                Text(text = "Rechazar lobby", style = MaterialTheme.typography.labelLarge)
            }
        }
        item {
            OutlinedButton(
                onClick = onCancelar,
                modifier = Modifier.fillMaxWidth().heightIn(min = altoBoton),
                shape = FullShape,
                border = BorderStroke(1.dp, colores.outline),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = colores.surface.copy(alpha = 0.85f),
                    contentColor = colores.primary,
                ),
            ) {
                Text(text = "Cancelar", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun FiltrosPanel(
    filtros: List<Filtro>,
    filtrosActivos: Map<String, Boolean>,
    palabras: String,
    palabrasModificadas: Boolean,
    onFiltroActivoChange: (String, Boolean) -> Unit,
    onPalabrasChange: (String) -> Unit,
    onGuardarPalabras: () -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    if (filtros.isEmpty()) {
        AdminVacio("Sin filtros configurados", "No hay políticas de moderación disponibles.")
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Text(
                text = "Filtros de moderación",
                style = MaterialTheme.typography.titleMedium,
                color = colores.onSurface,
            )
        }
        items(filtros, key = { it.id }) { filtro ->
            FiltroItem(
                filtro = filtro,
                activo = filtrosActivos[filtro.id] ?: filtro.estaActivo(),
                onActivoChange = { onFiltroActivoChange(filtro.id, it) },
            )
        }
        if (filtros.any { it is FiltroPalabrasProhibidas }) {
            item {
                OutlinedTextField(
                    value = palabras,
                    onValueChange = onPalabrasChange,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium,
                    label = { Text("Lista de palabras") },
                    supportingText = { Text("Un término por línea.") },
                    minLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colores.surface,
                        unfocusedContainerColor = colores.surface,
                    ),
                )
            }
            item {
                Button(
                    onClick = onGuardarPalabras,
                    enabled = palabrasModificadas && palabras.lineSequence().any { it.isNotBlank() },
                    modifier = Modifier.fillMaxWidth().heightIn(min = altoBoton),
                    shape = FullShape,
                ) {
                    Text(text = "Guardar palabras", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun FiltroItem(filtro: Filtro, activo: Boolean, onActivoChange: (Boolean) -> Unit) {
    val colores = MaterialTheme.colorScheme
    val descripcion = when (filtro) {
        is FiltroPalabrasProhibidas -> "Bloqueo por coincidencia de términos"
        is FiltroIA -> "Análisis automático de riesgo"
        is FiltroRevisionHumana -> "Cola de evaluación por moderadores"
        else -> "Política de moderación"
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = filtro.nombre,
                style = MaterialTheme.typography.titleMedium,
                color = colores.onSurface,
            )
            Text(
                text = descripcion,
                style = MaterialTheme.typography.labelSmall,
                color = colores.onSurfaceVariant,
            )
        }
        Switch(
            checked = activo,
            onCheckedChange = onActivoChange,
            modifier = Modifier.heightIn(min = altoBoton),
        )
    }
}

@Composable
private fun AdminCargando() {
    val colores = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Cargando el panel...",
            style = MaterialTheme.typography.bodyMedium,
            color = colores.onSurfaceVariant,
        )
        repeat(3) {
            Surface(
                modifier = Modifier.fillMaxWidth().height(AltoEsqueleto),
                shape = MaterialTheme.shapes.large,
                color = colores.surface.copy(alpha = OpacidadEsqueleto),
                border = BorderStroke(1.dp, colores.outlineVariant.copy(alpha = 0.4f)),
            ) {}
        }
    }
}

@Composable
private fun AdminVacio(titulo: String, mensaje: String) {
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        EstadoVacioCard(
            titulo = titulo,
            mensaje = mensaje,
        )
    }
}

@Composable
private fun AdminError(onReintentar: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = colores.surface,
            border = BorderStroke(1.dp, colores.outlineVariant.copy(alpha = 0.5f)),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = colores.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            modifier = Modifier.size(32.dp),
                            tint = colores.error,
                        )
                    }
                }
                Text(
                    text = "No se pudo cargar",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colores.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "No se aplicó ningún cambio. Intenta de nuevo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colores.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onReintentar,
                    modifier = Modifier.fillMaxWidth().heightIn(min = altoBoton),
                    shape = FullShape,
                ) {
                    Text(text = "Reintentar", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun AdminElementoNoDisponible(mensaje: String) {
    AdminVacio(titulo = "Contenido no disponible", mensaje = mensaje)
}

private fun tituloReportado(reporte: Reporte): String = when (val reportado = reporte.reportado) {
    is Lobby -> "Lobby · ${reportado.titulo}"
    is Usuario -> "Usuario · ${reportado.nombre}"
    else -> "Contenido · ${reportado.obtenerId()}"
}

private fun textoEstado(estado: EstadoReporte): String = when (estado) {
    EstadoReporte.PENDIENTE -> "Pendiente"
    EstadoReporte.RESUELTO -> "Resuelto"
    EstadoReporte.DESCARTADO -> "Descartado"
}

internal fun nivelRiesgo(nivel: Int): String = when {
    nivel <= 0 -> "bajo"
    nivel == 1 -> "medio"
    else -> "alto"
}

@Composable
private fun AdminPreview(
    state: AdminUiState,
    tab: AdminTab = AdminTab.REPORTES,
    vista: AdminVista = AdminVista.Panel,
    motivo: String = "",
    darkTheme: Boolean = false,
) {
    val filtroPalabras = FakeData.filtros.filterIsInstance<FiltroPalabrasProhibidas>().firstOrNull()
    MyApplicationTheme(darkTheme = darkTheme) {
        AuroraBackground(modifier = Modifier.fillMaxSize()) {
            AdminScreen(
                state = state,
                administrador = FakeData.administrador,
                tab = tab,
                vista = vista,
                estadosReportes = emptyMap(),
                filtrosActivos = FakeData.filtros.associate { it.id to it.estaActivo() },
                palabras = filtroPalabras?.palabrasProhibidas?.joinToString("\n").orEmpty(),
                palabrasModificadas = false,
                motivoRechazo = motivo,
                onTabSelected = {},
                onBack = {},
                onReporteSelected = {},
                onAccionReporte = { _, _ -> },
                onAprobarLobby = {},
                onRechazarLobby = {},
                onMotivoRechazoChange = {},
                onConfirmarRechazo = {},
                onCancelarRechazo = {},
                onFiltroActivoChange = { _, _ -> },
                onPalabrasChange = {},
                onGuardarPalabras = {},
                onReintentar = {},
            )
        }
    }
}

private fun contenidoPreview() = contenidoAdmin(FakeData.reportes, FakeData.lobbies, FakeData.filtros)

@Preview(name = "Reportes Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun ReportesClaroPreview() = AdminPreview(contenidoPreview(), darkTheme = false)

@Preview(name = "Reportes Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ReportesOscuroPreview() = AdminPreview(contenidoPreview(), darkTheme = true)

@Preview(name = "Acciones Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun DetalleClaroPreview() = AdminPreview(
    contenidoPreview(),
    vista = AdminVista.DetalleReporte(FakeData.reportes.first().id),
    darkTheme = false,
)

@Preview(name = "Acciones Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleOscuroPreview() = AdminPreview(
    contenidoPreview(),
    vista = AdminVista.DetalleReporte(FakeData.reportes.first().id),
    darkTheme = true,
)

@Preview(name = "Revisión Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun RevisionClaroPreview() = AdminPreview(contenidoPreview(), tab = AdminTab.REVISION, darkTheme = false)

@Preview(name = "Revisión Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RevisionOscuroPreview() = AdminPreview(contenidoPreview(), tab = AdminTab.REVISION, darkTheme = true)

@Preview(name = "Rechazo Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun RechazoClaroPreview() = AdminPreview(
    contenidoPreview(),
    tab = AdminTab.REVISION,
    vista = AdminVista.RechazoLobby("lobby-8"),
    darkTheme = false,
)

@Preview(name = "Rechazo Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RechazoOscuroPreview() = AdminPreview(
    contenidoPreview(),
    tab = AdminTab.REVISION,
    vista = AdminVista.RechazoLobby("lobby-8"),
    darkTheme = true,
)

@Preview(name = "Filtros Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun FiltrosClaroPreview() = AdminPreview(contenidoPreview(), tab = AdminTab.FILTROS, darkTheme = false)

@Preview(name = "Filtros Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FiltrosOscuroPreview() = AdminPreview(contenidoPreview(), tab = AdminTab.FILTROS, darkTheme = true)

@Preview(name = "Vacío Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun VacioClaroPreview() =
    AdminPreview(AdminUiState.Contenido(emptyList(), emptyList(), emptyList()), darkTheme = false)

@Preview(name = "Vacío Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun VacioOscuroPreview() =
    AdminPreview(AdminUiState.Contenido(emptyList(), emptyList(), emptyList()), darkTheme = true)

@Preview(name = "Cargando Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun CargandoClaroPreview() = AdminPreview(AdminUiState.Cargando, darkTheme = false)

@Preview(name = "Cargando Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CargandoOscuroPreview() = AdminPreview(AdminUiState.Cargando, darkTheme = true)

@Preview(name = "Error Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun ErrorClaroPreview() = AdminPreview(AdminUiState.Error, darkTheme = false)

@Preview(name = "Error Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ErrorOscuroPreview() = AdminPreview(AdminUiState.Error, darkTheme = true)
