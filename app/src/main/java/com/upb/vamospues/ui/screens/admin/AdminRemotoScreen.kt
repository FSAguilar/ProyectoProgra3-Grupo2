package com.upb.vamospues.ui.screens.admin

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.upb.vamospues.data.lobbies.PublicacionPendiente
import com.upb.vamospues.data.remote.vamospues.moderacion.DecisionReporte
import com.upb.vamospues.data.remote.vamospues.moderacion.ReporteRemoto
import com.upb.vamospues.data.remote.vamospues.moderacion.ReportesRemotos
import com.upb.vamospues.data.remote.vamospues.moderacion.TipoContenido
import com.upb.vamospues.model.enums.EstadoReporte
import com.upb.vamospues.ui.components.EstadoVacioCard
import com.upb.vamospues.ui.components.ExpressiveHeader
import com.upb.vamospues.ui.screens.moderacion.RevisionLocalUiState
import com.upb.vamospues.ui.screens.reportar.MotivoReporte
import com.upb.vamospues.ui.theme.MyApplicationTheme
import com.upb.vamospues.util.Resultado
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val formatoFechaPanel = DateTimeFormatter.ofPattern("d/M/yyyy · HH:mm")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdminRemotoScreen(
    administrador: Boolean, revision: RevisionLocalUiState, enviandoRevision: Boolean,
    mensajeRevision: String?, reportes: Resultado<ReportesRemotos>?, detalle: Resultado<ReporteRemoto>?,
    enviandoReporte: Boolean, mensajeReporte: String?,
    onRevisar: (String, Boolean, String?) -> Unit, onRecargarRevision: () -> Unit,
    onCargarReportes: (Boolean) -> Unit, onSeleccionarReporte: (String?) -> Unit,
    onResolverReporte: (String, DecisionReporte, String) -> Unit, onVolver: () -> Unit,
) {
    val tabs = if (administrador) AdminTab.entries else listOf(AdminTab.REVISION)
    var tab by rememberSaveable(administrador) { mutableStateOf(tabs.first()) }
    var rechazando by rememberSaveable { mutableStateOf<String?>(null) }
    var reporteId by rememberSaveable { mutableStateOf<String?>(null) }
    val publicacion = revision.pendientes.firstOrNull { it.id == rechazando }
    fun volver() {
        when {
            publicacion != null -> if (!enviandoRevision) rechazando = null
            reporteId != null -> if (!enviandoReporte) reporteId = null
            else -> onVolver()
        }
    }
    BackHandler(reporteId != null || publicacion != null) { volver() }
    LaunchedEffect(tab) { if (tab == AdminTab.REPORTES && reportes == null) onCargarReportes(false) }
    LaunchedEffect(reporteId) { onSeleccionarReporte(reporteId) }
    Scaffold(
        containerColor = Color.Transparent,
        topBar = { ExpressiveHeader(if (reporteId == null) "Administración" else "Detalle del reporte", onVolver = ::volver) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            PrimaryTabRow(selectedTabIndex = tabs.indexOf(tab), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                tabs.forEach { opcion ->
                    Tab(selected = tab == opcion, onClick = {
                        if (!enviandoReporte && !enviandoRevision) {
                            tab = opcion
                            rechazando = null
                            reporteId = null
                        }
                    }, text = { Text(opcion.etiqueta, style = MaterialTheme.typography.labelSmall) })
                }
            }
            when (tab) {
                AdminTab.REVISION -> if (publicacion != null) {
                    RechazarPublicacion(publicacion, enviandoRevision, mensajeRevision, ::volver) { motivo ->
                        onRevisar(publicacion.id, false, motivo)
                    }
                } else RevisionPendiente(revision, enviandoRevision, mensajeRevision,
                    onRecargarRevision, { onRevisar(it, true, null) }, { rechazando = it })
                AdminTab.REPORTES -> if (reporteId == null) {
                    ListaReportes(reportes, mensajeReporte, onCargarReportes) { reporteId = it }
                } else {
                    val id = requireNotNull(reporteId)
                    DetalleReporte(detalle, enviandoReporte, mensajeReporte, { onSeleccionarReporte(id) }) { accion, motivo ->
                        onResolverReporte(id, accion, motivo)
                    }
                }
                AdminTab.FILTROS -> FiltrosRemotos()
            }
        }
    }
}

@Composable
private fun RevisionPendiente(
    state: RevisionLocalUiState, enviando: Boolean, mensaje: String?,
    recargar: () -> Unit, aprobar: (String) -> Unit, rechazar: (String) -> Unit,
) {
    when {
        state.cargando -> CargaPanel("Cargando el panel…")
        state.error -> ErrorPanel(state.aviso, recargar)
        state.pendientes.isEmpty() -> Column(Modifier.padding(top = 16.dp)) {
            mensaje?.let { Text(it, Modifier.padding(bottom = 8.dp)) }
            EstadoVacioCard("Sin publicaciones pendientes", "No hay contenido pendiente en esta pestaña.")
        }
        else -> LazyColumn(
            contentPadding = PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Text("Esperan revisión humana", style = MaterialTheme.typography.titleMedium)
                if (enviando) LinearProgressIndicator(Modifier.fillMaxWidth())
                mensaje?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            }
            items(state.pendientes, key = { it.id }) { publicacion ->
                TarjetaPanel {
                    Text(publicacion.titulo, style = MaterialTheme.typography.titleMedium)
                    val metadatos = listOfNotNull(publicacion.organizador,
                        publicacion.fechaHora?.format(formatoFechaPanel), publicacion.categoria)
                    if (metadatos.isNotEmpty()) Text(metadatos.joinToString(" · "))
                    EtiquetaPanel("Pendiente de revisión")
                    Text(publicacion.descripcion)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Button(onClick = { aprobar(publicacion.id) }, enabled = !enviando,
                            modifier = Modifier.weight(1f)) { Text("Aprobar") }
                        Button(onClick = { rechazar(publicacion.id) }, enabled = !enviando,
                            colors = coloresDestructivos(), modifier = Modifier.weight(1f)) { Text("Rechazar") }
                    }
                }
            }
        }
    }
}

@Composable
private fun RechazarPublicacion(
    publicacion: PublicacionPendiente, enviando: Boolean, mensaje: String?, cancelar: () -> Unit,
    rechazar: (String) -> Unit,
) {
    var motivo by rememberSaveable(publicacion.id) { mutableStateOf("") }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Rechazar publicación", style = MaterialTheme.typography.headlineSmall)
        Text(publicacion.titulo, style = MaterialTheme.typography.titleMedium)
        Text("La persona organizadora recibirá este motivo. Sé claro y específico.")
        OutlinedTextField(motivo, { if (it.length <= 500) motivo = it }, Modifier.fillMaxWidth(),
            label = { Text("Motivo obligatorio") }, enabled = !enviando, isError = motivo.isBlank(),
            supportingText = { if (motivo.isBlank()) Text("Escribe un motivo antes de rechazar.") },
            minLines = 2)
        if (enviando) LinearProgressIndicator(Modifier.fillMaxWidth())
        mensaje?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button({ rechazar(motivo) }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
            enabled = motivo.isNotBlank() && !enviando, colors = coloresDestructivos()) { Text("Rechazar lobby") }
        OutlinedButton(cancelar, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !enviando) { Text("Cancelar") }
    }
}

@Composable
private fun ListaReportes(
    estado: Resultado<ReportesRemotos>?, mensaje: String?, cargar: (Boolean) -> Unit, seleccionar: (String) -> Unit,
) {
    when (estado) {
        null -> CargaPanel("Cargando el panel…")
        is Resultado.Error -> ErrorPanel(estado.mensaje) { cargar(false) }
        is Resultado.Exito -> if (estado.datos.reportes.isEmpty()) {
            Column(Modifier.padding(top = 16.dp)) {
                EstadoVacioCard("Sin reportes pendientes", "No hay contenido pendiente en esta pestaña.")
            }
        } else LazyColumn(contentPadding = PaddingValues(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text("Reportes de la comunidad", style = MaterialTheme.typography.titleMedium)
                mensaje?.let { Text(it) }
            }
            items(estado.datos.reportes, key = { it.id }) { reporte ->
                Surface(onClick = { seleccionar(reporte.id) }, color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = MaterialTheme.shapes.large, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${reporte.tipo.etiqueta()} · ${reporte.referencia}", style = MaterialTheme.typography.titleMedium)
                        Text(motivoVisible(reporte.motivo))
                        Text(formatoFechaPanel.format(reporte.creadoEn.atZone(ZoneId.systemDefault())),
                            style = MaterialTheme.typography.bodySmall)
                        EtiquetaPanel(reporte.estado.etiqueta())
                    }
                }
            }
            if (estado.datos.siguiente != null) item {
                TextButton(onClick = { cargar(true) }) { Text("Cargar más reportes") }
            }
        }
    }
}

@Composable
private fun DetalleReporte(
    estado: Resultado<ReporteRemoto>?, enviando: Boolean, mensaje: String?,
    reintentar: () -> Unit, resolver: (DecisionReporte, String) -> Unit,
) {
    when (estado) {
        null -> CargaPanel("Cargando el reporte…")
        is Resultado.Error -> ErrorPanel(estado.mensaje, reintentar)
        is Resultado.Exito -> {
            val reporte = estado.datos
            var decision by rememberSaveable(reporte.id) { mutableStateOf<DecisionReporte?>(null) }
            var motivo by rememberSaveable(reporte.id) { mutableStateOf("") }
            Column(Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EtiquetaPanel(reporte.estado.etiqueta())
                Text("${reporte.tipo.etiqueta()} reportado", style = MaterialTheme.typography.headlineSmall)
                TarjetaPanel {
                    Text(reporte.referencia, style = MaterialTheme.typography.titleMedium)
                    Text("Motivo: ${motivoVisible(reporte.motivo)}")
                    reporte.detalle?.let { Text("Detalle: $it") }
                    reporte.evidencia?.let { Text(it) }
                    reporte.motivoResolucion?.let { Text("Resolución: $it") }
                }
                mensaje?.let { Text(it) }
                if (reporte.estado == EstadoReporte.PENDIENTE) {
                    Text("Acciones de moderación", style = MaterialTheme.typography.titleMedium)
                    OutlinedButton({ decision = DecisionReporte.DESCARTAR; motivo = "" },
                        Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !enviando) { Text("Descartar") }
                    Button({ decision = DecisionReporte.RESOLVER; motivo = "" },
                        Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !enviando) { Text("Resolver reporte") }
                }
                if (enviando) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            val accion = decision
            if (accion != null && reporte.estado == EstadoReporte.PENDIENTE) AlertDialog(
                onDismissRequest = { if (!enviando) decision = null },
                title = { Text(if (accion == DecisionReporte.DESCARTAR) "Descartar reporte" else "Resolver reporte") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("La decisión y su motivo quedarán registrados en el reporte.")
                        OutlinedTextField(motivo, { if (it.length <= 500) motivo = it },
                            label = { Text("Motivo obligatorio") }, enabled = !enviando)
                        mensaje?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                        if (enviando) LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                },
                confirmButton = { TextButton({ resolver(accion, motivo) }, enabled = motivo.isNotBlank() && !enviando) { Text("Confirmar") } },
                dismissButton = { TextButton({ decision = null }, enabled = !enviando) { Text("Cancelar") } },
            )
        }
    }
}

@Composable
private fun FiltrosRemotos() {
    Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Filtros de moderación", style = MaterialTheme.typography.titleMedium)
        TarjetaPanel { Text("Palabras prohibidas", style = MaterialTheme.typography.titleMedium); Text("Configuración remota no disponible.") }
        TarjetaPanel { Text("IA", style = MaterialTheme.typography.titleMedium); Text("Análisis automático no disponible.") }
        TarjetaPanel { Text("Revisión humana", style = MaterialTheme.typography.titleMedium); Text("Activa en el servidor. Disponible en Revisión pendiente.") }
    }
}

@Composable
private fun TarjetaPanel(contenido: @Composable ColumnScope.() -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = contenido)
    }
}

@Composable
private fun EtiquetaPanel(texto: String) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.extraLarge) {
        Text(texto, Modifier.padding(horizontal = 16.dp, vertical = 8.dp), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun CargaPanel(mensaje: String) {
    Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(mensaje)
        repeat(3) {
            Surface(Modifier.fillMaxWidth().height(112.dp), color = MaterialTheme.colorScheme.surfaceContainer,
                shape = MaterialTheme.shapes.large) {}
        }
    }
}

@Composable
private fun ErrorPanel(mensaje: String, reintentar: () -> Unit) {
    Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TarjetaPanel {
            Text("No se pudo cargar", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.error)
            Text(mensaje)
        }
        Button(reintentar, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Reintentar") }
    }
}

@Composable
private fun coloresDestructivos() = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer,
)
private fun TipoContenido.etiqueta() = if (this == TipoContenido.LOBBY) "Lobby" else "Mensaje"
private fun EstadoReporte.etiqueta() = name.lowercase().replaceFirstChar { it.uppercase() }
private fun motivoVisible(codigo: String) = MotivoReporte.entries.firstOrNull { it.name == codigo }?.texto ?: codigo

@Preview(name = "Revisión vacía · Light", showBackground = true)
@Preview(name = "Revisión vacía · Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RevisionVaciaPreview() = MyApplicationTheme {
    RevisionPendiente(RevisionLocalUiState(""), false, null, {}, {}, {})
}

@Preview(name = "Panel cargando", showBackground = true)
@Composable
private fun PanelCargandoPreview() = MyApplicationTheme { CargaPanel("Cargando el panel…") }

@Preview(name = "Panel error", showBackground = true)
@Composable
private fun PanelErrorPreview() = MyApplicationTheme { ErrorPanel("Intenta de nuevo.", {}) }
