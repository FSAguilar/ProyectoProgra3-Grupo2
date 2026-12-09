package com.example.vamospues.ui.screens.explorar

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.vamospues.Config
import com.example.vamospues.data.FakeData
import com.example.vamospues.model.estado.Activo
import com.example.vamospues.ui.components.AuroraBackground
import com.example.vamospues.ui.components.DemoEstadoSelector
import com.example.vamospues.ui.components.EstadoVacioCard
import com.example.vamospues.ui.components.LobbyCard
import com.example.vamospues.ui.theme.BrandTypography
import com.example.vamospues.ui.theme.FullShape
import com.example.vamospues.ui.theme.MyApplicationTheme
import java.time.LocalDate

private const val CrearLobby = "Crear lobby"

@Composable
fun ExplorarScreen(
    onLobbyClick: (String) -> Unit,
    onCreateLobbyClick: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExplorarViewModel? = null,
) {
    val demo = Config.modoDemoEnUi()
    val modelo = if (demo) null else viewModel ?: viewModel(factory = ExplorarViewModel.factory(LocalContext.current))
    var categoriaDemo by rememberSaveable { mutableStateOf<String?>("Fútbol") }
    var radioDemo by rememberSaveable { mutableStateOf(RADIO_DEFECTO_KM) }
    val state = modelo?.uiState?.collectAsStateWithLifecycle()?.value ?: ExplorarUiState.Cargando(categoriaDemo, radioDemo)
    var varianteDemo by rememberSaveable { mutableStateOf<ExplorarUiVariant?>(null) }

    val estadoMostrado = if (demo) {
        aplicarVarianteDemo(state, varianteDemo ?: ExplorarUiVariant.CONTENIDO)
    } else {
        state
    }

    ExplorarScreen(
        state = estadoMostrado,
        onCategoriaSelected = { categoria ->
            varianteDemo = null
            if (modelo == null) categoriaDemo = categoria.takeUnless { it == categoriaDemo }
            else modelo.alternarCategoria(categoria)
        },
        onRadioSelected = { radioKm ->
            varianteDemo = null
            if (modelo == null) radioDemo = radioKm else modelo.seleccionarRadioKm(radioKm)
        },
        onLobbyClick = onLobbyClick,
        onCreateLobbyClick = onCreateLobbyClick,
        onReintentar = {
            varianteDemo = null
            modelo?.reintentar()
        },
        modifier = modifier,
        selectorDemo = if (demo) {
            {
                val actual = varianteDemo ?: when (estadoMostrado) {
                    is ExplorarUiState.Cargando -> ExplorarUiVariant.CARGANDO
                    is ExplorarUiState.Error -> ExplorarUiVariant.ERROR
                    is ExplorarUiState.SinResultados -> ExplorarUiVariant.SIN_RESULTADOS
                    is ExplorarUiState.Contenido -> ExplorarUiVariant.CONTENIDO
                }
                DemoEstadoSelector(
                    estados = ExplorarUiVariant.entries.map { it.etiqueta },
                    estadoActual = actual.etiqueta,
                    onEstadoSelected = { etiqueta ->
                        varianteDemo = ExplorarUiVariant.entries.first { it.etiqueta == etiqueta }
                    },
                )
            }
        } else null,
    )
}

@Composable
fun ExplorarScreen(
    state: ExplorarUiState,
    onCategoriaSelected: (String) -> Unit,
    onRadioSelected: (Int) -> Unit,
    onLobbyClick: (String) -> Unit,
    onCreateLobbyClick: () -> Unit,
    onReintentar: () -> Unit,
    modifier: Modifier = Modifier,
    selectorDemo: (@Composable () -> Unit)? = null,
) {
    val colores = MaterialTheme.colorScheme
    val mostrarCrear = state is ExplorarUiState.Contenido || state is ExplorarUiState.SinResultados
    val categorias = when (state) {
        is ExplorarUiState.Contenido -> state.categorias
        is ExplorarUiState.SinResultados -> state.categorias
        else -> CATEGORIAS_EXPLORAR_DEFECTO
    }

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
            selectorDemo?.invoke()
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 12.dp,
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
                        categorias.forEach { nombre ->
                            FiltroExplorar(
                                etiqueta = nombre,
                                seleccionado = nombre == state.categoriaSeleccionada,
                                onClick = { onCategoriaSelected(nombre) },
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
                            RADIOS_KM_DISPONIBLES.forEach { radioKm ->
                                FiltroExplorar(
                                    etiqueta = "$radioKm km",
                                    seleccionado = radioKm == state.radioKmSeleccionado,
                                    onClick = { onRadioSelected(radioKm) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                when (state) {
                    is ExplorarUiState.Contenido -> {
                        item {
                            val subtituloOrigen = if (state.tieneOrigenUbicacion) {
                                "CERCA DE TI  ·  SOLO LOBBIES PÚBLICOS"
                            } else {
                                "SOLO LOBBIES PÚBLICOS  ·  SIN ORIGEN DE UBICACIÓN"
                            }
                            Text(
                                subtituloOrigen,
                                style = MaterialTheme.typography.labelSmall,
                                color = colores.onSurface,
                            )
                        }
                        items(state.lobbies, key = { it.id }) { lobby ->
                            TarjetaExplorar(
                                lobby = lobby,
                                fechaReferencia = state.fechaReferencia,
                                onClick = { onLobbyClick(lobby.id) },
                            )
                        }
                    }
                    is ExplorarUiState.SinResultados -> item {
                        val mensajeVacio = if (state.tieneOrigenUbicacion) {
                            "No hay planes con estos filtros. Prueba un radio mayor."
                        } else {
                            "No hay planes públicos activos para los filtros seleccionados."
                        }
                        EstadoVacioCard(
                            titulo = "Sin lobbies cerca",
                            mensaje = mensajeVacio,
                        )
                    }
                    is ExplorarUiState.Cargando -> item { CargandoExplorar() }
                    is ExplorarUiState.Error -> item { ErrorExplorar(onReintentar) }
                }
            }
        }
    }
}

private fun aplicarVarianteDemo(
    base: ExplorarUiState,
    variante: ExplorarUiVariant,
): ExplorarUiState {
    val hoyDemo = LocalDate.of(2026, 12, 4)
    val lobbiesDemo = FakeData.lobbies
        .filter { it.esPublico() && it.estadoActual is Activo }
        .mapIndexed { indice, lobby ->
            val distancia = if (indice == 0) 1200.0 else 3400.0
            ExplorarLobbyItem(
                id = lobby.id,
                titulo = lobby.titulo,
                categoriaNombre = lobby.categoria.nombre,
                fechaHora = lobby.fechaHora,
                nombreLugar = lobby.ubicacion.nombreLugar,
                cuposDisponibles = lobby.cuposDisponibles(),
                cupoMaximo = lobby.cupoMaximo,
                nivelTexto = lobby.nivel.name.lowercase().replaceFirstChar { it.uppercase() },
                distanciaMetros = distancia,
                distanciaTexto = formatearDistancia(distancia),
            )
        }
        .filter {
            (base.categoriaSeleccionada == null || it.categoriaNombre == base.categoriaSeleccionada) &&
                (it.distanciaMetros ?: 0.0) <= base.radioKmSeleccionado * 1000
        }
    if (lobbiesDemo.isEmpty() && variante in setOf(ExplorarUiVariant.CONTENIDO, ExplorarUiVariant.PARTICIPANDO)) {
        return ExplorarUiState.SinResultados(CATEGORIAS_EXPLORAR_DEFECTO, base.categoriaSeleccionada,
            base.radioKmSeleccionado, tieneOrigenUbicacion = true)
    }
    return when (variante) {
        ExplorarUiVariant.CONTENIDO -> ExplorarUiState.Contenido(
            lobbies = lobbiesDemo,
            categorias = CATEGORIAS_EXPLORAR_DEFECTO,
            categoriaSeleccionada = base.categoriaSeleccionada,
            radioKmSeleccionado = base.radioKmSeleccionado,
            tieneOrigenUbicacion = true,
            fechaReferencia = hoyDemo,
        )
        ExplorarUiVariant.PARTICIPANDO -> ExplorarUiState.Contenido(
            lobbies = lobbiesDemo.mapIndexed { index, item ->
                if (index == 0 && item.cuposDisponibles > 0) {
                    item.copy(cuposDisponibles = item.cuposDisponibles - 1)
                } else {
                    item
                }
            },
            categorias = CATEGORIAS_EXPLORAR_DEFECTO,
            categoriaSeleccionada = base.categoriaSeleccionada,
            radioKmSeleccionado = base.radioKmSeleccionado,
            tieneOrigenUbicacion = true,
            fechaReferencia = hoyDemo,
        )
        ExplorarUiVariant.SIN_RESULTADOS -> ExplorarUiState.SinResultados(
            categorias = CATEGORIAS_EXPLORAR_DEFECTO,
            categoriaSeleccionada = base.categoriaSeleccionada,
            radioKmSeleccionado = base.radioKmSeleccionado,
            tieneOrigenUbicacion = false,
        )
        ExplorarUiVariant.CARGANDO -> ExplorarUiState.Cargando(
            categoriaSeleccionada = base.categoriaSeleccionada,
            radioKmSeleccionado = base.radioKmSeleccionado,
        )
        ExplorarUiVariant.ERROR -> ExplorarUiState.Error(
            mensaje = "No pudimos cargar",
            categoriaSeleccionada = base.categoriaSeleccionada,
            radioKmSeleccionado = base.radioKmSeleccionado,
        )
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
private fun TarjetaExplorar(
    lobby: ExplorarLobbyItem,
    fechaReferencia: LocalDate,
    onClick: () -> Unit,
) {
    val disponibles = lobby.cuposDisponibles.coerceAtLeast(0)
    val ocupados = (lobby.cupoMaximo - disponibles).coerceAtLeast(0)
    val etiquetaCupos = when (disponibles) {
        0 -> "Completo"
        1 -> "Queda 1 lugar"
        else -> "Quedan $disponibles lugares"
    }

    LobbyCard(
        titulo = lobby.titulo,
        subtitulo = "${lobby.categoriaNombre} · ${formatearFechaLobby(lobby.fechaHora, fechaReferencia)}",
        ubicacionTexto = "${lobby.nombreLugar} · ${lobby.distanciaTexto}",
        cuposTexto = "$etiquetaCupos · $ocupados/${lobby.cupoMaximo}",
        cuposProgress = ocupados.toFloat() / lobby.cupoMaximo.coerceAtLeast(1),
        nivelTexto = lobby.nivelTexto,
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
    val estado = aplicarVarianteDemo(ExplorarUiState.Cargando("Fútbol", 5), variante)
    MyApplicationTheme {
        AuroraBackground(Modifier.fillMaxSize()) {
            ExplorarScreen(
                state = estado,
                onCategoriaSelected = {},
                onRadioSelected = {},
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
