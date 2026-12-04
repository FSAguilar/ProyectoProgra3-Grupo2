package com.example.vamospues.ui.screens.mislobbies

import android.content.res.Configuration
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.vamospues.model.Categoria
import com.example.vamospues.model.Lobby
import com.example.vamospues.model.Usuario
import com.example.vamospues.model.enums.NivelHabilidad
import com.example.vamospues.model.enums.TipoAcceso
import com.example.vamospues.model.enums.Visibilidad
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.model.estado.Bloqueado
import com.example.vamospues.model.estado.Finalizado
import com.example.vamospues.ui.components.AuroraBackground
import com.example.vamospues.ui.components.EstadoVacioCard
import com.example.vamospues.ui.components.ExpressiveHeader
import com.example.vamospues.ui.components.LobbyCard
import com.example.vamospues.ui.theme.FullShape
import com.example.vamospues.ui.theme.MyApplicationTheme
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class MisLobbiesTab(val etiqueta: String) {
    CREADOS("Creados"),
    PARTICIPACIONES("Participaciones"),
}

sealed interface MisLobbiesUiState {
    data class Contenido(
        val creados: List<Lobby>,
        val participaciones: List<Lobby>,
    ) : MisLobbiesUiState

    data object Cargando : MisLobbiesUiState
    data object Error : MisLobbiesUiState
}

internal fun misLobbiesDe(usuario: Usuario, lobbies: List<Lobby>): MisLobbiesUiState.Contenido {
    val creados = lobbies.filter { it.organizador.id == usuario.id }.distinctBy { it.id }
    val idsCreados = creados.mapTo(mutableSetOf()) { it.id }
    val participaciones = lobbies.filter { lobby ->
        lobby.id !in idsCreados && lobby.participaciones.any { it.participante.id == usuario.id }
    }.distinctBy { it.id }
    return MisLobbiesUiState.Contenido(creados, participaciones)
}

private val formatoFechaLobby = DateTimeFormatter.ofPattern("d MMM · HH:mm", Locale.forLanguageTag("es"))
private val formatoFechaHistorial = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es"))

@Composable
fun MisLobbiesScreen(
    onLobbyClick: (String) -> Unit,
    onExplorar: () -> Unit,
    onCrearLobby: (() -> Unit)? = null,
    onVolver: (() -> Unit)? = null,
    viewModel: MisLobbiesViewModel = viewModel(factory = MisLobbiesViewModel.factory(LocalContext.current)),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val tab by viewModel.tab.collectAsStateWithLifecycle()
    val usuarioActualId by viewModel.usuarioActualId.collectAsStateWithLifecycle()

    MisLobbiesScreen(
        state = state,
        tab = tab,
        onTabSelected = viewModel::seleccionarTab,
        onLobbyClick = onLobbyClick,
        onExplorar = onExplorar,
        onReintentar = viewModel::reintentar,
        selectorDemo = null,
        onCrearLobby = onCrearLobby,
        onVolver = onVolver,
        usuarioActualId = usuarioActualId,
    )
}

@Composable
fun MisLobbiesScreen(
    state: MisLobbiesUiState,
    tab: MisLobbiesTab,
    onTabSelected: (MisLobbiesTab) -> Unit,
    onLobbyClick: (String) -> Unit,
    onExplorar: () -> Unit,
    onReintentar: () -> Unit,
    selectorDemo: (@Composable () -> Unit)? = null,
    onCrearLobby: (() -> Unit)? = null,
    onVolver: (() -> Unit)? = null,
    usuarioActualId: String? = null,
) {
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val accionVolver: () -> Unit = onVolver ?: { backDispatcher?.onBackPressed() }
    val mostrarFabCrear = state is MisLobbiesUiState.Contenido &&
        tab == MisLobbiesTab.CREADOS &&
        state.creados.isEmpty()

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            ExpressiveHeader(
                titulo = "Mis lobbies",
                onVolver = accionVolver,
            )
        },
        floatingActionButton = {
            if (mostrarFabCrear) {
                ExtendedFloatingActionButton(
                    onClick = onCrearLobby ?: onExplorar,
                    icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                    text = { Text(text = "Crear lobby", style = MaterialTheme.typography.labelLarge) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = FullShape,
                )
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            EncabezadoMisLobbies(tab = tab, onTabSelected = onTabSelected)
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (state) {
                    MisLobbiesUiState.Cargando -> MisLobbiesCargandoCard()
                    MisLobbiesUiState.Error -> MisLobbiesErrorCard(onReintentar)
                    is MisLobbiesUiState.Contenido -> {
                        when (tab) {
                            MisLobbiesTab.CREADOS -> {
                                if (state.creados.isEmpty()) {
                                    Box(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp),
                                        contentAlignment = Alignment.TopCenter,
                                    ) {
                                        EstadoVacioCard(
                                            titulo = "Tu próximo plan empieza aquí",
                                            mensaje = "Todavía no has creado un lobby. Comparte tu primer plan con la comunidad.",
                                        )
                                    }
                                } else {
                                    ListaCreados(state.creados, onLobbyClick)
                                }
                            }
                            MisLobbiesTab.PARTICIPACIONES -> {
                                if (state.participaciones.isEmpty()) {
                                    Box(
                                        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp),
                                        contentAlignment = Alignment.TopCenter,
                                    ) {
                                        EstadoVacioCard(
                                            titulo = "Aún no hay participaciones",
                                            mensaje = "Cuando te unas a un lobby, lo encontrarás aquí.",
                                        )
                                    }
                                } else {
                                    ListaParticipaciones(
                                        lobbies = state.participaciones,
                                        usuarioActualId = usuarioActualId,
                                        onLobbyClick = onLobbyClick,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            selectorDemo?.invoke()
        }
    }
}

@Composable
private fun EncabezadoMisLobbies(
    tab: MisLobbiesTab,
    onTabSelected: (MisLobbiesTab) -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = "MIS LOBBIES",
            style = MaterialTheme.typography.labelSmall,
            color = colores.onSurfaceVariant,
        )
        Text(
            text = "Momentos por compartir",
            style = MaterialTheme.typography.headlineLarge,
            color = colores.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MisLobbiesTab.entries.forEach { opcion ->
                val seleccionado = opcion == tab
                Surface(
                    onClick = { onTabSelected(opcion) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    shape = FullShape,
                    color = if (seleccionado) colores.primaryContainer else colores.surface,
                    contentColor = if (seleccionado) colores.onPrimaryContainer else colores.onSurfaceVariant,
                    border = if (seleccionado) null else BorderStroke(1.dp, colores.outlineVariant),
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = opcion.etiqueta,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ListaCreados(lobbies: List<Lobby>, onLobbyClick: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "Organizador · Tus convocatorias",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(lobbies, key = { it.id }) { lobby ->
            TarjetaLobbyMisLobbies(lobby = lobby, onLobbyClick = onLobbyClick)
        }
    }
}

@Composable
private fun ListaParticipaciones(
    lobbies: List<Lobby>,
    usuarioActualId: String?,
    onLobbyClick: (String) -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    val activos = lobbies.filterNot { it.estadoActual is Finalizado || it.estadoActual is Bloqueado }
    val historial = lobbies.filter { it.estadoActual is Finalizado || it.estadoActual is Bloqueado }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (activos.isNotEmpty()) {
            item {
                Text(
                    text = "Participante · Próximo encuentro",
                    style = MaterialTheme.typography.labelSmall,
                    color = colores.onSurfaceVariant,
                )
            }
            items(activos, key = { it.id }) { lobby ->
                TarjetaLobbyMisLobbies(lobby = lobby, onLobbyClick = onLobbyClick)
            }
        }
        if (historial.isNotEmpty()) {
            item {
                if (activos.isNotEmpty()) Spacer(Modifier.height(4.dp))
                Text(
                    text = "Historial",
                    style = MaterialTheme.typography.labelSmall,
                    color = colores.onSurfaceVariant,
                )
            }
            items(historial, key = { "hist-${it.id}" }) { lobby ->
                val fecha = lobby.fechaHora.format(formatoFechaHistorial).trimEnd('.')
                val estado = if (lobby.estadoActual is Bloqueado) "Bloqueado" else "Finalizado"
                val asistio = lobby.participaciones.any {
                    (usuarioActualId == null || it.participante.id == usuarioActualId) && it.checkInRealizado
                }
                val subtitulo = if (asistio) "$fecha · $estado · Asististe" else "$fecha · $estado"
                Surface(
                    onClick = { onLobbyClick(lobby.id) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = colores.surface,
                    border = BorderStroke(1.dp, colores.outlineVariant.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    ) {
                        Text(
                            text = lobby.titulo,
                            style = MaterialTheme.typography.titleMedium,
                            color = colores.onSurface,
                        )
                        Text(
                            text = subtitulo,
                            style = MaterialTheme.typography.labelSmall,
                            color = colores.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaLobbyMisLobbies(lobby: Lobby, onLobbyClick: (String) -> Unit) {
    val disponibles = lobby.cuposDisponibles()
    val ocupados = lobby.cupoMaximo - disponibles
    val cupoLabel = when (disponibles) {
        0 -> "Completo"
        1 -> "Queda 1 lugar"
        else -> "Quedan $disponibles lugares"
    }
    LobbyCard(
        titulo = lobby.titulo,
        subtitulo = "${lobby.categoria.nombre} · ${lobby.fechaHora.format(formatoFechaLobby)}",
        ubicacionTexto = lobby.ubicacion.nombreLugar,
        cuposTexto = "$cupoLabel · $ocupados/${lobby.cupoMaximo}",
        cuposProgress = ocupados.toFloat() / lobby.cupoMaximo.coerceAtLeast(1),
        nivelTexto = lobby.nivel.name.lowercase().replaceFirstChar { it.uppercase() },
        onClick = { onLobbyClick(lobby.id) },
    )
}

@Composable
private fun MisLobbiesCargandoCard() {
    val colores = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.extraLarge,
            color = colores.surface,
            border = BorderStroke(1.dp, colores.outlineVariant.copy(alpha = 0.5f)),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = colores.surfaceContainerHigh.copy(alpha = 0.7f),
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.AccessTime,
                            contentDescription = null,
                            tint = colores.primary,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                }
                Text(
                    text = "Cargando tus lobbies...",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colores.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Estamos preparando tus encuentros.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colores.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun MisLobbiesErrorCard(onReintentar: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 24.dp),
        contentAlignment = Alignment.TopCenter,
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
                    text = "No pudimos cargar",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colores.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Revisa tu conexión. Tus lobbies no se han perdido.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colores.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onReintentar,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = FullShape,
                ) {
                    Text(text = "Reintentar", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun MisLobbiesPreview(
    state: MisLobbiesUiState,
    tab: MisLobbiesTab = MisLobbiesTab.CREADOS,
    darkTheme: Boolean = false,
) {
    MyApplicationTheme(darkTheme = darkTheme) {
        AuroraBackground(modifier = Modifier.fillMaxSize()) {
            MisLobbiesScreen(
                state = state,
                tab = tab,
                onTabSelected = {},
                onLobbyClick = {},
                onExplorar = {},
                onReintentar = {},
                onCrearLobby = {},
                onVolver = {},
            )
        }
    }
}

private fun participacionesPreview(): MisLobbiesUiState.Contenido {
    val organizador = Usuario("org-preview", "Lucía Ramos", "lucia@example.com")
    val asistente = Usuario("usr-preview", "Nicolás Herrera", "nicolas@example.com")
    val futbol = Categoria("futbol", "Fútbol", false)
    val cine = Categoria("cine", "Cine", false)
    val activo = organizador.crearLobby(
        id = "prev-1",
        titulo = "Fútbol al caer la tarde",
        descripcion = "Partido abierto",
        fechaHora = LocalDateTime.of(2026, 12, 4, 19, 0),
        cupoMaximo = 10,
        tipoAcceso = TipoAcceso.AUTOMATICO,
        visibilidad = Visibilidad.PUBLICO,
        categoria = futbol,
        latitud = -16.50,
        longitud = -68.13,
        nombreLugar = "Cancha Los Pinos",
        direccion = "Av. Los Pinos",
        referencia = "Entrada principal",
        nivel = NivelHabilidad.PRINCIPIANTE,
    ).apply {
        cambiarEstado(Activo())
        asistente.unirseALobby(this)
    }
    val finalizado = organizador.crearLobby(
        id = "prev-2",
        titulo = "Cine de domingo",
        descripcion = "Función comunitaria",
        fechaHora = LocalDateTime.of(2026, 12, 10, 16, 0),
        cupoMaximo = 8,
        tipoAcceso = TipoAcceso.AUTOMATICO,
        visibilidad = Visibilidad.PUBLICO,
        categoria = cine,
        latitud = -16.50,
        longitud = -68.12,
        nombreLugar = "Cine del Barrio",
        direccion = "Calle del Teatro",
        referencia = "Sala 1",
        nivel = NivelHabilidad.PRINCIPIANTE,
    ).apply {
        cambiarEstado(Activo())
        asistente.unirseALobby(this).marcarCheckIn()
        estadoActual.iniciar(this)
        estadoActual.finalizar(this)
    }
    return MisLobbiesUiState.Contenido(
        creados = emptyList(),
        participaciones = listOf(activo, finalizado),
    )
}

@Preview(name = "Creados Vacío Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun CreadosVacioClaroPreview() =
    MisLobbiesPreview(MisLobbiesUiState.Contenido(emptyList(), emptyList()), MisLobbiesTab.CREADOS, darkTheme = false)

@Preview(name = "Creados Vacío Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CreadosVacioOscuroPreview() =
    MisLobbiesPreview(MisLobbiesUiState.Contenido(emptyList(), emptyList()), MisLobbiesTab.CREADOS, darkTheme = true)

@Preview(name = "Participaciones Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun ParticipacionesClaroPreview() =
    MisLobbiesPreview(participacionesPreview(), MisLobbiesTab.PARTICIPACIONES, darkTheme = false)

@Preview(name = "Participaciones Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ParticipacionesOscuroPreview() =
    MisLobbiesPreview(participacionesPreview(), MisLobbiesTab.PARTICIPACIONES, darkTheme = true)

@Preview(name = "Sin resultados Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun SinResultadosClaroPreview() =
    MisLobbiesPreview(MisLobbiesUiState.Contenido(emptyList(), emptyList()), MisLobbiesTab.PARTICIPACIONES, darkTheme = false)

@Preview(name = "Sin resultados Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SinResultadosOscuroPreview() =
    MisLobbiesPreview(MisLobbiesUiState.Contenido(emptyList(), emptyList()), MisLobbiesTab.PARTICIPACIONES, darkTheme = true)

@Preview(name = "Cargando Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun CargandoClaroPreview() =
    MisLobbiesPreview(MisLobbiesUiState.Cargando, MisLobbiesTab.CREADOS, darkTheme = false)

@Preview(name = "Cargando Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CargandoOscuroPreview() =
    MisLobbiesPreview(MisLobbiesUiState.Cargando, MisLobbiesTab.CREADOS, darkTheme = true)

@Preview(name = "Error Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun ErrorClaroPreview() =
    MisLobbiesPreview(MisLobbiesUiState.Error, MisLobbiesTab.CREADOS, darkTheme = false)

@Preview(name = "Error Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ErrorOscuroPreview() =
    MisLobbiesPreview(MisLobbiesUiState.Error, MisLobbiesTab.CREADOS, darkTheme = true)

@Preview(name = "Participando Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun ParticipandoClaroPreview() =
    MisLobbiesPreview(participacionesPreview(), MisLobbiesTab.PARTICIPACIONES, darkTheme = false)

@Preview(name = "Participando Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ParticipandoOscuroPreview() =
    MisLobbiesPreview(participacionesPreview(), MisLobbiesTab.PARTICIPACIONES, darkTheme = true)
