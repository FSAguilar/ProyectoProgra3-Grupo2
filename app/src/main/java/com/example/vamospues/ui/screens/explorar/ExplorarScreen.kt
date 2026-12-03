package com.example.vamospues.ui.screens.explorar

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.vamospues.Config
import com.example.vamospues.data.FakeData
import com.example.vamospues.model.Lobby
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.ui.components.AuroraBackground
import com.example.vamospues.ui.components.DemoEstadoSelector
import com.example.vamospues.ui.components.EstadoVacioCard
import com.example.vamospues.ui.components.LobbyCard
import com.example.vamospues.ui.theme.BrandTypography
import com.example.vamospues.ui.theme.FullShape
import com.example.vamospues.ui.theme.MyApplicationTheme
import java.time.format.DateTimeFormatter

enum class ExplorarUiVariant(val etiqueta: String) {
    CONTENIDO("Contenido"),
    SIN_RESULTADOS("Sin resultados"),
    CARGANDO("Cargando"),
    ERROR("Error"),
    PARTICIPANDO("Participando"),
}

private const val CrearLobby = "Crear lobby"
private const val LobbyParticipandoDemo = "lobby-1"
private val Categorias = listOf("Fútbol", "Vóley", "Cine", "Juegos")
private val Radios = listOf("2 km", "5 km", "10 km")
private val FormatoHora = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun ExplorarScreen(
    lobbies: List<Lobby> = FakeData.lobbies,
    onLobbyClick: (String) -> Unit,
    onCreateLobbyClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var categoria by rememberSaveable { mutableStateOf<String?>("Fútbol") }
    var radio by rememberSaveable { mutableStateOf("5 km") }
    var varianteDemo by rememberSaveable { mutableStateOf(ExplorarUiVariant.CONTENIDO) }

    val lobbiesPublicos = lobbies.filter { lobby ->
        val nombre = lobby.categoria.nombre
        val coincideCategoria = categoria == null ||
            nombre.equals(categoria, ignoreCase = true) ||
            (categoria == "Juegos" && nombre.equals("Juegos de mesa", ignoreCase = true))
        lobby.esPublico() && lobby.estadoActual is Activo && coincideCategoria
    }
    val variante = if (varianteDemo.muestraLobbies() && lobbiesPublicos.isEmpty()) {
        ExplorarUiVariant.SIN_RESULTADOS
    } else {
        varianteDemo
    }

    VistaExplorar(
        variante = variante,
        lobbies = lobbiesPublicos,
        categoria = categoria,
        radio = radio,
        onCategoria = { categoria = if (categoria == it) null else it },
        onRadio = { radio = it },
        onLobbyClick = onLobbyClick,
        onCreateLobbyClick = onCreateLobbyClick,
        onReintentar = { varianteDemo = ExplorarUiVariant.CONTENIDO },
        modifier = modifier,
        selectorDemo = {
            if (Config.MODO_DEMO) {
                DemoEstadoSelector(
                    estados = ExplorarUiVariant.entries.map { it.etiqueta },
                    estadoActual = varianteDemo.etiqueta,
                    onEstadoSelected = { etiqueta ->
                        varianteDemo = ExplorarUiVariant.entries.first { it.etiqueta == etiqueta }
                    },
                )
            }
        },
    )
}

private fun ExplorarUiVariant.muestraLobbies() =
    this == ExplorarUiVariant.CONTENIDO || this == ExplorarUiVariant.PARTICIPANDO

@Composable
private fun VistaExplorar(
    variante: ExplorarUiVariant,
    lobbies: List<Lobby>,
    categoria: String?,
    radio: String,
    onCategoria: (String) -> Unit,
    onRadio: (String) -> Unit,
    onLobbyClick: (String) -> Unit,
    onCreateLobbyClick: () -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
    selectorDemo: @Composable () -> Unit = {},
) {
    val colores = MaterialTheme.colorScheme
    val mostrarCrear = variante.muestraLobbies() || variante == ExplorarUiVariant.SIN_RESULTADOS

    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = colores.onSurface,
        floatingActionButton = {
            if (mostrarCrear) {
                Button(
                    onClick = onCreateLobbyClick,
                    modifier = Modifier.heightIn(min = 48.dp),
                    shape = FullShape,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(CrearLobby)
                }
            }
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            selectorDemo()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp, top = 12.dp,
                    bottom = if (mostrarCrear) 80.dp else 16.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    EncabezadoExplorar()
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Categorias.forEach { nombre ->
                            FiltroExplorar(
                                etiqueta = nombre,
                                seleccionado = nombre == categoria,
                                onClick = { onCategoria(nombre) },
                                modifier = Modifier.weight(1f),
                                conBorde = true,
                            )
                        }
                    }
                }
                item {
                    Surface(shape = FullShape, color = colores.surface) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(4.dp).selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Radios.forEach { distancia ->
                                FiltroExplorar(
                                    etiqueta = distancia,
                                    seleccionado = distancia == radio,
                                    onClick = { onRadio(distancia) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                when (variante) {
                    ExplorarUiVariant.CONTENIDO, ExplorarUiVariant.PARTICIPANDO -> {
                        item {
                            Text(
                                "CERCA DE TI  ·  SOLO LOBBIES PÚBLICOS",
                                style = MaterialTheme.typography.labelSmall,
                                color = colores.onSurface,
                            )
                        }
                        items(lobbies, key = { it.id }) { lobby ->
                            TarjetaExplorar(
                                lobby = lobby,
                                simularParticipacion = variante == ExplorarUiVariant.PARTICIPANDO &&
                                    lobby.id == LobbyParticipandoDemo,
                                onClick = { onLobbyClick(lobby.id) },
                            )
                        }
                    }
                    ExplorarUiVariant.SIN_RESULTADOS -> item {
                        EstadoVacioCard(
                            titulo = "Sin lobbies cerca",
                            mensaje = "No hay planes con estos filtros. Prueba un radio de 10 km.",
                        )
                    }
                    ExplorarUiVariant.CARGANDO -> item { CargandoExplorar() }
                    ExplorarUiVariant.ERROR -> item { ErrorExplorar(onReintentar) }
                }
            }
        }
    }
}

@Composable
private fun EncabezadoExplorar() {
    val colores = MaterialTheme.colorScheme
    Column {
        Text(
            text = buildAnnotatedString {
                append("vamos")
                withStyle(SpanStyle(color = colores.primary)) { append("pues.") }
            },
            style = BrandTypography,
            color = colores.onSurface,
        )
        Spacer(Modifier.height(28.dp))
        Text(
            "VAMOSPUES · CERCA DE TI",
            style = MaterialTheme.typography.labelSmall,
            color = colores.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                "Un buen día\npara un plan",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.headlineLarge,
                color = colores.onSurface,
            )
            Icon(
                Icons.Outlined.StarBorder,
                contentDescription = null,
                modifier = Modifier.padding(top = 12.dp, end = 16.dp).size(24.dp),
                tint = colores.secondary,
            )
        }
    }
}

@Composable
private fun FiltroExplorar(
    etiqueta: String,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    conBorde: Boolean = false,
) {
    val colores = MaterialTheme.colorScheme
    val forma = if (conBorde) MaterialTheme.shapes.medium else FullShape
    Surface(
        modifier = modifier,
        shape = forma,
        color = if (seleccionado) colores.primaryContainer else colores.surface,
        contentColor = if (seleccionado) colores.onPrimaryContainer else colores.onSurface,
        border = if (conBorde && !seleccionado) BorderStroke(1.dp, colores.outline) else null,
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 48.dp)
                .selectable(selected = seleccionado, onClick = onClick, role = Role.RadioButton)
                .padding(horizontal = 4.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(etiqueta, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun TarjetaExplorar(lobby: Lobby, simularParticipacion: Boolean, onClick: () -> Unit) {
    val disponibles = lobby.cuposDisponibles()
    val ocupados = lobby.cupoMaximo - disponibles
    val ocupadosVisibles = if (simularParticipacion && ocupados == 8 && lobby.cupoMaximo == 10) 9 else ocupados
    val cuposVisibles = lobby.cupoMaximo - ocupadosVisibles
    val etiquetaCupos = when (cuposVisibles) {
        0 -> "Completo"
        1 -> "Queda 1 lugar"
        else -> "Quedan $cuposVisibles lugares"
    }
    val distancia = if (lobby.id == LobbyParticipandoDemo) "1,2 km" else "3,4 km"

    LobbyCard(
        titulo = lobby.titulo,
        subtitulo = "${lobby.categoria.nombre} · Hoy, ${lobby.fechaHora.format(FormatoHora)}",
        ubicacionTexto = "${lobby.ubicacion.nombreLugar} · $distancia",
        cuposTexto = "$etiquetaCupos · $ocupadosVisibles/${lobby.cupoMaximo}",
        cuposProgress = ocupadosVisibles.toFloat() / lobby.cupoMaximo.coerceAtLeast(1),
        nivelTexto = lobby.nivel.name.lowercase().replaceFirstChar { it.uppercase() },
        onClick = onClick,
    )
}

@Composable
private fun CargandoExplorar() {
    val colores = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(4.dp).clip(FullShape),
            trackColor = colores.surfaceContainer,
        )
        Text("Buscando lobbies cercanos...", style = MaterialTheme.typography.bodyMedium)
        repeat(2) {
            Surface(shape = MaterialTheme.shapes.large, color = colores.surfaceContainer) {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Spacer(Modifier.fillMaxWidth(0.76f).height(16.dp).background(colores.surfaceContainerHigh, FullShape))
                    Spacer(Modifier.fillMaxWidth(0.57f).height(12.dp).background(colores.surfaceContainerHigh, FullShape))
                }
            }
        }
    }
}

@Composable
private fun ErrorExplorar(onReintentar: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Icon(
                    Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.error,
                )
                Text("No pudimos cargar", style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(
                    "Revisa tu conexión y vuelve a intentarlo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        Button(
            onClick = onReintentar,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = FullShape,
        ) {
            Text("Reintentar")
        }
    }
}

@Composable
private fun VistaPreviaExplorar(variante: ExplorarUiVariant) {
    MyApplicationTheme {
        AuroraBackground(Modifier.fillMaxSize()) {
            VistaExplorar(
                variante = variante,
                lobbies = FakeData.lobbies.filter { it.esPublico() && it.estadoActual is Activo },
                categoria = "Fútbol",
                radio = "5 km",
                onCategoria = {},
                onRadio = {},
                onLobbyClick = {},
                onCreateLobbyClick = {},
                onReintentar = {},
            )
        }
    }
}

@Preview(name = "Contenido · Light", widthDp = 360, heightDp = 680)
@Preview(name = "Contenido · Dark", widthDp = 360, heightDp = 680, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ExplorarScreenPreview() = VistaPreviaExplorar(ExplorarUiVariant.CONTENIDO)

@Preview(name = "Sin resultados · Light", widthDp = 360, heightDp = 680)
@Preview(name = "Sin resultados · Dark", widthDp = 360, heightDp = 680, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ExplorarSinResultadosPreview() = VistaPreviaExplorar(ExplorarUiVariant.SIN_RESULTADOS)

@Preview(name = "Cargando · Light", widthDp = 360, heightDp = 680)
@Preview(name = "Cargando · Dark", widthDp = 360, heightDp = 680, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ExplorarCargandoPreview() = VistaPreviaExplorar(ExplorarUiVariant.CARGANDO)

@Preview(name = "Error · Light", widthDp = 360, heightDp = 680)
@Preview(name = "Error · Dark", widthDp = 360, heightDp = 680, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ExplorarErrorPreview() = VistaPreviaExplorar(ExplorarUiVariant.ERROR)

@Preview(name = "Participando · Light", widthDp = 360, heightDp = 680)
@Preview(name = "Participando · Dark", widthDp = 360, heightDp = 680, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ExplorarParticipandoPreview() = VistaPreviaExplorar(ExplorarUiVariant.PARTICIPANDO)
