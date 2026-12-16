package com.upb.vamospues.ui.screens.detalle

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.SportsVolleyball
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.upb.vamospues.ui.components.AuroraBackground
import com.upb.vamospues.ui.components.CupoIndicator
import com.upb.vamospues.ui.components.ParticipanteItem
import com.upb.vamospues.ui.components.UbicacionBlock
import com.upb.vamospues.ui.theme.FullShape
import com.upb.vamospues.ui.theme.MyApplicationTheme
import com.upb.vamospues.ui.theme.honeyMistColors

private const val TituloPantalla = "Detalle del lobby"

/** Texto del chip, nota bajo participantes y botón para cada variante del Figma. */
private data class PresentacionAccion(
    val chip: String,
    val nota: String,
    val boton: String,
    val habilitado: Boolean,
    val alerta: Boolean = false,
)

private fun presentacion(lobby: DetalleLobbyUi, accion: AccionDetalle): PresentacionAccion {
    val visibles = participantesVisibles(lobby, accion).count { it.estadoTexto == "Confirmado" }
    val restantes = lobby.confirmados - visibles
    val confirmadosExtra = if (lobby.participantes != null && restantes > 0) {
        "+$restantes participantes confirmados"
    } else {
        "${lobby.confirmados} participantes confirmados"
    }
    val lugares = when (lobby.cuposDisponibles) {
        1 -> "Queda 1 lugar"
        else -> "Quedan ${lobby.cuposDisponibles} lugares"
    }
    val chipBuscando = "Buscando gente"
    val chipLleno = "Cupo lleno"
    return when (accion) {
        AccionDetalle.UNIRME -> PresentacionAccion(chipBuscando, "$lugares · Acceso directo", "Unirme", true)
        AccionDetalle.SOLICITAR -> PresentacionAccion(
            chip = chipBuscando,
            nota = if (lobby.esPrivado) "Invitación válida · Requiere aprobación" else "$lugares · Requiere aprobación",
            boton = "Solicitar unirme",
            habilitado = true,
        )
        AccionDetalle.PENDIENTE -> PresentacionAccion(
            chipBuscando, "Tu solicitud está en espera; no ocupa cupo.", "Pendiente de aprobación", false,
        )
        AccionDetalle.CUPO_LLENO -> PresentacionAccion(chipLleno, confirmadosExtra, "Cupo lleno", false)
        AccionDetalle.CHECK_IN -> PresentacionAccion(
            chip = if (lobby.cuposDisponibles == 0) chipLleno else chipBuscando,
            nota = "El check-in está disponible hoy.",
            boton = "Check-in",
            habilitado = true,
        )
        AccionDetalle.EN_PROCESO -> PresentacionAccion("En proceso", confirmadosExtra, "Evento en proceso", false)
        AccionDetalle.FINALIZADO -> PresentacionAccion(
            "Finalizado", "El chat está en modo solo lectura.", "Evento finalizado", false,
        )
        AccionDetalle.BLOQUEADO -> PresentacionAccion(
            if (lobby.cancelado) "Cancelado" else "Bloqueado",
            if (lobby.cancelado) "El organizador canceló el lobby. El chat queda en solo lectura."
            else "Bloqueado por moderación.",
            if (lobby.cancelado) "Lobby cancelado" else "Lobby bloqueado", false, alerta = !lobby.cancelado,
        )
        AccionDetalle.EN_REVISION -> PresentacionAccion(
            "En revisión", "El lobby aún no es visible: está en revisión de moderación.", "En revisión", false,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DetalleLobbyScreen(
    state: DetalleUiState,
    menuAbierto: Boolean,
    onMenuAbiertoChange: (Boolean) -> Unit,
    onVolver: () -> Unit,
    onReportar: () -> Unit,
    onComoLlegar: () -> Unit,
    onAccion: (AccionDetalle) -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    selectorDemo: (@Composable () -> Unit)? = null,
    mapa: (@Composable () -> Unit)? = null,
    participacion: (@Composable () -> Unit)? = null,
    /** Slot opcional debajo de UbicacionBlock; P-13 lo llena con `WeatherSection`. */
    clima: (@Composable () -> Unit)? = null,
    accionesMenu: List<Pair<String, () -> Unit>>? = null,
) {
    val colores = MaterialTheme.colorScheme
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = colores.onSurface,
        topBar = {
            TopAppBar(
                title = { Text(TituloPantalla, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onVolver) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                },
                actions = {
                    if (state is DetalleUiState.Contenido && accionesMenu?.isEmpty() != true) {
                        Box {
                            IconButton(onClick = { onMenuAbiertoChange(true) }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Más opciones")
                            }
                            DropdownMenu(
                                expanded = menuAbierto,
                                onDismissRequest = { onMenuAbiertoChange(false) },
                                containerColor = colores.surfaceContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.widthIn(min = 160.dp),
                            ) {
                                (accionesMenu ?: listOf("Reportar" to onReportar)).forEach { (etiqueta, accion) ->
                                    DropdownMenuItem(text = { Text(etiqueta) }, onClick = {
                                        onMenuAbiertoChange(false)
                                        accion()
                                    })
                                }
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = colores.onSurface,
                ),
            )
        },
        bottomBar = {
            if (state is DetalleUiState.Contenido) {
                Column {
                    state.motivoRestriccion?.let { Text(it, Modifier.padding(horizontal = 16.dp)) }
                    BotonAccion(state.lobby, state.accion, onAccion, state.accionPermitida)
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            selectorDemo?.invoke()
            when (state) {
                DetalleUiState.Cargando -> DetalleCargando()
                is DetalleUiState.Error -> DetalleError(state.noEncontrado, onReintentar, onVolver)
                is DetalleUiState.Contenido -> DetalleContenido(state.lobby, state.accion, onComoLlegar, clima, mapa, participacion)
            }
        }
    }
}

@Composable
private fun DetalleContenido(
    lobby: DetalleLobbyUi,
    accion: AccionDetalle,
    onComoLlegar: () -> Unit,
    clima: (@Composable () -> Unit)? = null,
    mapa: (@Composable () -> Unit)? = null,
    participacion: (@Composable () -> Unit)? = null,
) {
    val presentacion = presentacion(lobby, accion)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { EncabezadoLobby(lobby) }
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        stateDescription = buildString {
                            append("Estado: ${presentacion.chip}")
                            if (lobby.esPrivado) append(". Lobby privado")
                        }
                    },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (accion == AccionDetalle.CHECK_IN) {
                    Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                } else {
                    Arrangement.spacedBy(8.dp)
                },
            ) {
                InsigniaDetalle(presentacion.chip, accion)
                if (lobby.esPrivado) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Privado",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
        item { OrganizadorFila(lobby.organizador, lobby.karmaOrganizador) }
        if (accion == AccionDetalle.CHECK_IN) {
            item { AvisoCheckIn() }
        }
        item {
            UbicacionBlock(
                nombreLugar = lobby.nombreLugar,
                direccion = lobby.direccion,
                referencia = lobby.referencia,
                onComoLlegarClick = onComoLlegar,
                mapa = mapa,
            )
        }
        if (participacion != null) item { participacion() }
        if (clima != null) {
            item { clima() }
        }
        item {
            Text(
                text = "Participantes · ${lobby.confirmados} de ${lobby.cupoMaximo}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .semantics {
                        heading()
                        contentDescription =
                            "Participantes: ${lobby.confirmados} de ${lobby.cupoMaximo} cupos ocupados"
                    },
            )
        }
        item {
            val disponibilidad = when (lobby.cuposDisponibles) {
                0 -> "Completo"
                1 -> "Queda 1 lugar"
                else -> "Quedan ${lobby.cuposDisponibles} lugares"
            }
            CupoIndicator(
                text = "$disponibilidad · ${lobby.confirmados}/${lobby.cupoMaximo}",
                progress = lobby.confirmados.toFloat() / lobby.cupoMaximo.coerceAtLeast(1),
            )
        }
        mensajeListadoParticipantes(lobby)?.let { mensaje ->
            item {
                Text(
                    text = mensaje,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(participantesVisibles(lobby, accion)) { participante ->
            ParticipanteItem(nombre = participante.nombre, estadoTexto = participante.estadoTexto)
        }
        item {
            Text(
                text = presentacion.nota,
                style = MaterialTheme.typography.labelSmall,
                color = if (presentacion.alerta) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
        }
    }
}

@Composable
private fun OrganizadorFila(nombre: String, karma: Int?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.AccountCircle,
            contentDescription = "Avatar de $nombre",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(40.dp),
        )
        Spacer(Modifier.width(16.dp))
        Column {
            Text(
                text = nombre,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = if (karma == null) "Organizador/a" else "Organizador/a · Karma $karma",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun BotonAccion(lobby: DetalleLobbyUi, accion: AccionDetalle, onAccion: (AccionDetalle) -> Unit, accionPermitida: Boolean) {
    val presentacion = presentacion(lobby, accion)
    Surface(color = Color.Transparent) {
        Button(
            onClick = { onAccion(accion) },
            enabled = presentacion.habilitado && accionPermitida,
            shape = FullShape,
            colors = ButtonDefaults.buttonColors(
                disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .heightIn(min = 48.dp)
                .semantics {
                    if (!presentacion.habilitado) stateDescription = "No disponible"
                },
        ) {
            Text(presentacion.boton, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun EncabezadoLobby(lobby: DetalleLobbyUi) {
    val colores = MaterialTheme.colorScheme
    val categoria = lobby.resumen.split(" · ").getOrNull(1)
    val icono = when (categoria) {
        "Fútbol" -> Icons.Outlined.SportsSoccer
        "Vóley" -> Icons.Outlined.SportsVolleyball
        "Cine" -> Icons.Outlined.Movie
        "Juegos", "Juegos de mesa" -> Icons.Outlined.SportsEsports
        else -> null
    }
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.horizontalGradient(listOf(colores.tertiaryContainer, MaterialTheme.honeyMistColors.accentBlue)))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (icono != null) {
            Icon(
                icono,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = colores.onTertiaryContainer,
            )
        }
        Text(
            lobby.titulo,
            style = MaterialTheme.typography.headlineSmall,
            color = colores.onTertiaryContainer,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            lobby.resumen,
            style = MaterialTheme.typography.bodySmall,
            color = colores.onTertiaryContainer,
        )
    }
}

@Composable
private fun InsigniaDetalle(texto: String, accion: AccionDetalle) {
    val colores = MaterialTheme.colorScheme
    val (fondo, contenido) = when {
        accion == AccionDetalle.BLOQUEADO -> colores.errorContainer to colores.onErrorContainer
        accion == AccionDetalle.EN_REVISION -> colores.secondaryContainer to colores.onSecondaryContainer
        texto == "Cupo lleno" || accion == AccionDetalle.FINALIZADO ->
            colores.surfaceContainer to colores.onSurfaceVariant
        else -> colores.tertiaryContainer to colores.onTertiaryContainer
    }
    Surface(shape = FullShape, color = fondo, contentColor = contenido) {
        Text(
            texto,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelSmall,
        )
    }
}

@Composable
private fun AvisoCheckIn() {
    val colores = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.horizontalGradient(listOf(colores.secondaryContainer, colores.tertiaryContainer)))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            Icons.Rounded.QrCodeScanner,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = colores.onTertiaryContainer,
        )
        Text(
            "Confirma tu llegada",
            style = MaterialTheme.typography.headlineSmall,
            color = colores.onTertiaryContainer,
            textAlign = TextAlign.Center,
        )
        Text(
            "Cada encuentro cuenta.",
            style = MaterialTheme.typography.bodyMedium,
            color = colores.onTertiaryContainer,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DetalleCargando() {
    val colores = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(FullShape),
            trackColor = colores.surfaceContainer,
        )
        Text("Cargando el lobby…", style = MaterialTheme.typography.bodyMedium)
        repeat(3) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = colores.surfaceContainer,
                modifier = Modifier.fillMaxWidth().height(112.dp),
            ) {}
        }
    }
}

@Composable
private fun DetalleError(noEncontrado: Boolean, onReintentar: () -> Unit, onVolver: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = colores.surface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = colores.error,
                    modifier = Modifier.size(48.dp),
                )
                Text(
                    "No pudimos abrir el lobby",
                    modifier = Modifier.padding(horizontal = 8.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                )
                Text(
                    if (noEncontrado) "Este lobby no existe o ya no está disponible."
                    else "Revisa tu conexión e inténtalo nuevamente.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colores.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Button(
            onClick = if (noEncontrado) onVolver else onReintentar,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = FullShape,
        ) {
            Text(if (noEncontrado) "Volver" else "Reintentar")
        }
    }
}

// ---------- Previews ----------

private val lobbyMuestra = DetalleLobbyUi(
    id = "lobby-1",
    titulo = "Fútbol al caer la tarde",
    resumen = "Hoy, 19:00 · Fútbol · Principiante",
    esPrivado = false,
    requiereAprobacion = false,
    organizador = "Lucía Ramos",
    karmaOrganizador = 128,
    nombreLugar = "Cancha Los Pinos",
    direccion = "Av. Los Pinos 240, Lima",
    referencia = "Puerta 2, junto al kiosco",
    confirmados = 8,
    cupoMaximo = 10,
    participantes = listOf("Lucía Ramos", "Diego Soto", "Ana Ríos", "Mateo Cruz", "Sofía Vargas")
        .map { ParticipanteUi(it, "Confirmado") },
    nombreUsuarioActual = "Nicolás Herrera",
)

private val lobbyLleno = lobbyMuestra.copy(confirmados = 10)

@Composable
private fun PreviewDetalle(
    state: DetalleUiState,
    menuAbierto: Boolean = false,
    clima: (@Composable () -> Unit)? = null,
) {
    MyApplicationTheme {
        AuroraBackground(Modifier.fillMaxSize()) {
            DetalleLobbyScreen(
                state = state,
                menuAbierto = menuAbierto,
                onMenuAbiertoChange = {},
                onVolver = {},
                onReportar = {},
                onComoLlegar = {},
                onAccion = {},
                onReintentar = {},
                clima = clima,
            )
        }
    }
}

@Preview(name = "Unirme con clima · Claro", widthDp = 360, heightDp = 1000)
@Preview(name = "Unirme con clima · Oscuro", widthDp = 360, heightDp = 1000, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleConClimaPreview() = PreviewDetalle(
    DetalleUiState.Contenido(lobbyMuestra, AccionDetalle.UNIRME),
    clima = {
        WeatherSection(
            state = WeatherUiState.ConPronostico(pronosticoPreview, actualizadoEnMillis = 0L, desactualizado = false),
            onReintentar = {},
        )
    },
)

@Preview(name = "Unirme · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "Unirme · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleUnirmePreview() = PreviewDetalle(DetalleUiState.Contenido(lobbyMuestra, AccionDetalle.UNIRME))

@Preview(name = "Solicitar · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "Solicitar · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleSolicitarPreview() = PreviewDetalle(DetalleUiState.Contenido(lobbyMuestra.copy(esPrivado = true, requiereAprobacion = true), AccionDetalle.SOLICITAR))

@Preview(name = "Pendiente · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "Pendiente · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetallePendientePreview() = PreviewDetalle(DetalleUiState.Contenido(lobbyMuestra, AccionDetalle.PENDIENTE))

@Preview(name = "Cupo lleno · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "Cupo lleno · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleCupoLlenoPreview() = PreviewDetalle(DetalleUiState.Contenido(lobbyLleno, AccionDetalle.CUPO_LLENO))

@Preview(name = "Check-in · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "Check-in · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleCheckInPreview() = PreviewDetalle(DetalleUiState.Contenido(lobbyLleno, AccionDetalle.CHECK_IN))

@Preview(name = "En proceso · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "En proceso · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleEnProcesoPreview() = PreviewDetalle(DetalleUiState.Contenido(lobbyLleno, AccionDetalle.EN_PROCESO))

@Preview(name = "Finalizado · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "Finalizado · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleFinalizadoPreview() = PreviewDetalle(DetalleUiState.Contenido(lobbyLleno, AccionDetalle.FINALIZADO))

@Preview(name = "Bloqueado · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "Bloqueado · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleBloqueadoPreview() = PreviewDetalle(DetalleUiState.Contenido(lobbyLleno, AccionDetalle.BLOQUEADO))

@Preview(name = "Menú Reportar · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "Menú Reportar · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleMenuPreview() = PreviewDetalle(DetalleUiState.Contenido(lobbyMuestra, AccionDetalle.UNIRME), menuAbierto = true)

@Preview(name = "Cargando · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "Cargando · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleCargandoPreview() = PreviewDetalle(DetalleUiState.Cargando)

@Preview(name = "Error · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "Error · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleErrorPreview() = PreviewDetalle(DetalleUiState.Error())

@Preview(name = "No encontrado · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "No encontrado · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleNoEncontradoPreview() = PreviewDetalle(DetalleUiState.Error(noEncontrado = true))

@Preview(name = "En revisión · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "En revisión · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleEnRevisionPreview() = PreviewDetalle(DetalleUiState.Contenido(lobbyMuestra, AccionDetalle.EN_REVISION))

@Preview(name = "Participando · acción actual · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "Participando · acción actual · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DetalleParticipandoPreview() = PreviewDetalle(DetalleUiState.Contenido(lobbyMuestra.copy(confirmados = 9), AccionDetalle.CHECK_IN))
