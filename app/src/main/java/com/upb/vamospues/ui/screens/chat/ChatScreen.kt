package com.upb.vamospues.ui.screens.chat

import android.content.res.Configuration
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.graphics.luminance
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
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.upb.vamospues.ui.components.AuroraBackground
import com.upb.vamospues.ui.components.EstadoVacioCard
import com.upb.vamospues.ui.components.ExpressiveHeader
import com.upb.vamospues.ui.theme.FullShape
import com.upb.vamospues.ui.theme.MyApplicationTheme
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val formatoHora = DateTimeFormatter.ofPattern("HH:mm")
private val formatoDia = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es"))
private val AltoEsqueleto = 120.dp
private const val OpacidadBannerSoloLectura = 0.65f
private const val OpacidadEsqueleto = 0.65f

@Composable
fun ChatScreen(
    state: ChatUiState,
    tituloLobby: String,
    confirmados: Int,
    borrador: String,
    onBorradorChange: (String) -> Unit,
    onEnviar: () -> Unit,
    onVotar: (encuestaId: String, opcionId: String) -> Unit,
    onCompartirUbicacion: (() -> Unit)?,
    onReintentar: () -> Unit,
    snackbarHostState: SnackbarHostState? = null,
    selectorDemo: (@Composable () -> Unit)? = null,
    onVolver: (() -> Unit)? = null,
    esperaConfirmados: Boolean = true,
    enviando: Boolean = false,
    errorEnvio: String? = null,
    errorActualizacion: String? = null,
    onCargarAnteriores: (() -> Unit)? = null,
    cargandoAnteriores: Boolean = false,
    lobbyCancelado: Boolean = false,
    onReportarMensaje: ((String) -> Unit)? = null,
) {
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val accionVolver: () -> Unit = onVolver ?: { backDispatcher?.onBackPressed() }

    Scaffold(
        modifier = Modifier.imePadding(),
        containerColor = Color.Transparent,
        topBar = {
            ExpressiveHeader(
                titulo = "Chat del lobby",
                onVolver = accionVolver,
            )
        },
        snackbarHost = { if (snackbarHostState != null) SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                when (state) {
                    ChatUiState.Cargando -> ChatCargando()
                    ChatUiState.Error -> ChatError(onReintentar, errorActualizacion)
                    ChatUiState.SinAcceso -> ChatError(onReintentar, "No tienes acceso a esta conversación.")
                    ChatUiState.Bloqueado -> {
                        Banner(
                            titulo = tituloLobby,
                            texto = if (esperaConfirmados) "Sin participantes confirmados"
                                else "Chat bloqueado",
                            icono = Icons.Outlined.Lock,
                        )
                        MensajeBloqueado(esperaConfirmados)
                    }
                    ChatUiState.SinMensajes -> {
                        BannerDisponible(tituloLobby, confirmados)
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            EstadoVacioCard(
                                titulo = "Todo listo para conversar",
                                mensaje = "Sé la primera persona en escribir. Coordinen aquí los detalles del encuentro.",
                            )
                        }
                        EntradaMensaje(false, borrador, onBorradorChange, onEnviar, onCompartirUbicacion, enviando)
                    }
                    is ChatUiState.Conversacion -> {
                        BannerDisponible(tituloLobby, confirmados)
                        Conversacion(
                            mensajes = state.mensajes,
                            encuestas = state.encuestas,
                            soloLectura = false,
                            onVotar = onVotar,
                            modifier = Modifier.weight(1f),
                            cargarAnteriores = onCargarAnteriores,
                            cargandoAnteriores = cargandoAnteriores,
                            onReportarMensaje = onReportarMensaje,
                        )
                        EntradaMensaje(false, borrador, onBorradorChange, onEnviar, onCompartirUbicacion, enviando)
                    }
                    is ChatUiState.SoloLectura -> {
                        Banner(
                            titulo = tituloLobby,
                            texto = when {
                                esperaConfirmados -> "Solo lectura · Se reactivará al confirmar un participante"
                                lobbyCancelado -> "Solo lectura · Lobby cancelado"
                                else -> "Solo lectura · Lobby finalizado"
                            },
                            icono = Icons.Outlined.Lock,
                            soloLectura = true,
                        )
                        Conversacion(
                            mensajes = state.mensajes,
                            encuestas = state.encuestas,
                            soloLectura = true,
                            onVotar = onVotar,
                            modifier = Modifier.weight(1f),
                            cargarAnteriores = onCargarAnteriores,
                            cargandoAnteriores = cargandoAnteriores,
                            onReportarMensaje = onReportarMensaje,
                        )
                        EntradaMensaje(true, "", onBorradorChange, onEnviar, onCompartirUbicacion, false)
                    }
                }
                val aviso = errorEnvio ?: errorActualizacion
                if (aviso != null && state != ChatUiState.Error && state != ChatUiState.SinAcceso) {
                    Text(
                        text = aviso,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
            selectorDemo?.invoke()
        }
    }
}

@Composable
private fun BannerDisponible(titulo: String, confirmados: Int) {
    Banner(titulo, if (confirmados == 1) "1 participante confirmado" else "$confirmados participantes confirmados", Icons.Outlined.Groups)
}

@Composable
private fun Banner(
    titulo: String,
    texto: String,
    icono: ImageVector,
    soloLectura: Boolean = false,
) {
    val colores = MaterialTheme.colorScheme
    val fondo = if (soloLectura) {
        colores.primaryContainer.copy(alpha = OpacidadBannerSoloLectura)
    } else {
        colores.primaryContainer
    }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = MaterialTheme.shapes.large,
        color = fondo,
        contentColor = colores.onPrimaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = colores.onPrimaryContainer,
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.titleMedium,
                    color = colores.onPrimaryContainer,
                )
                Text(
                    text = texto,
                    style = MaterialTheme.typography.labelSmall,
                    color = colores.onPrimaryContainer,
                )
            }
        }
    }
}

@Composable
private fun Conversacion(
    mensajes: List<MensajeChatUi>,
    encuestas: List<EncuestaChatUi>,
    soloLectura: Boolean,
    onVotar: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    cargarAnteriores: (() -> Unit)? = null,
    cargandoAnteriores: Boolean = false,
    onReportarMensaje: ((String) -> Unit)? = null,
) {
    val lista = rememberLazyListState()
    val ultimo = mensajes.lastOrNull()
    var ultimoVisto by remember { mutableStateOf(ultimo?.id) }
    LaunchedEffect(ultimo?.id) {
        if (ultimoVisto != ultimo?.id && (lista.firstVisibleItemIndex <= encuestas.size || ultimo?.esPropio == true)) {
            lista.animateScrollToItem(encuestas.size)
        }
        ultimoVisto = ultimo?.id
    }
    val dias = remember(mensajes) { mensajes.groupBy { it.fecha }.entries.reversed() }
    LazyColumn(
        state = lista,
        modifier = modifier.fillMaxWidth().padding(top = 8.dp).clipToBounds()
            .semantics { liveRegion = LiveRegionMode.Polite },
        reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top),
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        items(encuestas.asReversed(), key = { "encuesta-${it.id}" }) {
            Encuesta(it, soloLectura, onVotar)
        }
        dias.forEach { (fecha, mensajesDelDia) ->
            itemsIndexed(mensajesDelDia.asReversed(), key = { _, mensaje -> "mensaje-${mensaje.id}" }) { indice, mensaje ->
                val anterior = mensajesDelDia.getOrNull(mensajesDelDia.lastIndex - indice - 1)
                Burbuja(mensaje, iniciaGrupoChat(anterior, mensaje), onReportarMensaje?.let { reportar -> { reportar(mensaje.id) } })
            }
            item(key = "dia-$fecha") {
                val dia = when (fecha) {
                    null -> "HOY · ${mensajesDelDia.first().hora.format(formatoHora)}"
                    LocalDate.now() -> "HOY"
                    else -> fecha.format(formatoDia)
                }
                Text(
                    text = dia,
                    modifier = Modifier.fillMaxWidth(),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (cargarAnteriores != null) {
            item(key = "historial") {
                TextButton(
                    onClick = cargarAnteriores,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = !cargandoAnteriores,
                ) {
                    Text(if (cargandoAnteriores) "Cargando mensajes anteriores…" else "Cargar mensajes anteriores")
                }
            }
        }
    }
}

internal fun iniciaGrupoChat(anterior: MensajeChatUi?, mensaje: MensajeChatUi): Boolean =
    anterior == null || anterior.fecha != mensaje.fecha || anterior.autorId != mensaje.autorId ||
        anterior.esPropio != mensaje.esPropio ||
        mensaje.hora.toSecondOfDay() - anterior.hora.toSecondOfDay() !in 0..300

internal fun indiceColorAutor(autorId: String, cantidad: Int): Int = Math.floorMod(autorId.hashCode(), cantidad)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Burbuja(mensaje: MensajeChatUi, inicioGrupo: Boolean, onReportar: (() -> Unit)?) {
    val colores = MaterialTheme.colorScheme
    val fondo = if (mensaje.esPropio) colores.primaryContainer else colores.surface
    val texto = if (mensaje.esPropio) colores.onPrimaryContainer else colores.onSurface
    val paleta = listOf(colores.primary, colores.tertiary, colores.secondary,
        colores.onTertiaryContainer, colores.onSecondaryContainer, colores.error, colores.onSurface)
    val candidato = paleta[indiceColorAutor(mensaje.autorId, paleta.size)]
    val luminosidades = listOf(candidato.luminance(), fondo.luminance()).sorted()
    val colorAutor = if ((luminosidades[1] + 0.05f) / (luminosidades[0] + 0.05f) >= 4.5f) candidato else texto
    var menu by remember { mutableStateOf(false) }
    val acciones = if (onReportar != null && !mensaje.esPropio) {
        Modifier.heightIn(min = 48.dp).combinedClickable(
            onClick = { menu = true }, onLongClick = { menu = true },
            onClickLabel = "Opciones del mensaje", onLongClickLabel = "Opciones del mensaje",
        )
    } else Modifier
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (mensaje.esPropio) Arrangement.End else Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        if (!mensaje.esPropio) {
            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                if (inicioGrupo) Surface(Modifier.fillMaxSize(), shape = FullShape, color = fondo) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            mensaje.autor.trim().split(' ').filter(String::isNotBlank).take(2)
                                .joinToString("") { it.take(1).uppercase() },
                            style = MaterialTheme.typography.labelSmall, color = colorAutor,
                        )
                    }
                }
            }
        }
        Box {
            Surface(
                modifier = Modifier.fillMaxWidth(if (mensaje.esPropio) 0.83f else 0.92f).then(acciones),
                color = fondo, shape = if (inicioGrupo) MaterialTheme.shapes.large else MaterialTheme.shapes.medium,
            ) {
                Column(Modifier.padding(8.dp)) {
                    if (inicioGrupo) {
                        Text(
                            if (mensaje.organizador) "${mensaje.autor} · Organizador" else mensaje.autor,
                            style = MaterialTheme.typography.labelMedium, color = colorAutor,
                        )
                    }
                    Text(mensaje.texto, style = MaterialTheme.typography.bodyMedium, color = texto)
                    Text(mensaje.hora.format(formatoHora), Modifier.align(Alignment.End),
                        style = MaterialTheme.typography.labelSmall, color = texto)
                }
            }
            if (onReportar != null && !mensaje.esPropio) {
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Reportar mensaje") }, onClick = { menu = false; onReportar() })
                }
            }
        }
    }
}

@Composable
private fun Encuesta(encuesta: EncuestaChatUi, soloLectura: Boolean, onVotar: (String, String) -> Unit) {
    val total = encuesta.opciones.sumOf { it.votos }
    val colores = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colores.surface,
        border = BorderStroke(1.dp, colores.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = encuesta.pregunta,
                style = MaterialTheme.typography.titleMedium,
                color = colores.onSurface,
            )
            Text(
                text = if (soloLectura) "Encuesta cerrada · $total votos" else "Encuesta rápida · Elige una opción",
                style = MaterialTheme.typography.labelSmall,
                color = colores.onSurfaceVariant,
            )
            encuesta.opciones.forEach { opcion ->
                val seleccionada = encuesta.opcionSeleccionadaId == opcion.id
                val avance = if (total > 0) opcion.votos.toFloat() / total else 0f
                val colorBarra = if (seleccionada) colores.primary else colores.outline
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(
                        selected = seleccionada,
                        enabled = !soloLectura,
                        role = Role.RadioButton,
                        onClick = { onVotar(encuesta.id, opcion.id) },
                    ),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        if (seleccionada) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = colores.primary,
                            )
                        }
                        Text(
                            text = opcion.texto,
                            modifier = Modifier.weight(1f).padding(start = if (seleccionada) 4.dp else 0.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (seleccionada) colores.primary else colores.onSurface,
                        )
                        Text(
                            text = if (opcion.votos == 1) "1 voto" else "${opcion.votos} votos",
                            style = MaterialTheme.typography.labelSmall,
                            color = colores.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { avance },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = colorBarra,
                        trackColor = colores.outlineVariant.copy(alpha = 0.4f),
                        drawStopIndicator = {},
                    )
                }
            }
        }
    }
}

@Composable
private fun EntradaMensaje(
    soloLectura: Boolean,
    borrador: String,
    onBorradorChange: (String) -> Unit,
    onEnviar: () -> Unit,
    onCompartirUbicacion: (() -> Unit)?,
    enviando: Boolean,
) {
    val colores = MaterialTheme.colorScheme
    val puedeEnviar = !soloLectura && !enviando && borrador.isNotBlank()
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = MaterialTheme.shapes.medium,
        color = colores.surfaceContainer,
    ) {
        Row(Modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onCompartirUbicacion != null) {
                IconButton(onClick = onCompartirUbicacion, enabled = !soloLectura) {
                    Icon(
                        imageVector = Icons.Outlined.Place,
                        contentDescription = "Compartir ubicación",
                        tint = if (soloLectura) colores.outline else colores.primary,
                    )
                }
            } else {
                Spacer(Modifier.size(16.dp))
            }
            if (soloLectura) {
                Text(
                    text = "Solo lectura",
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colores.onSurfaceVariant,
                )
            } else {
                BasicTextField(
                    value = borrador,
                    onValueChange = onBorradorChange,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        .semantics { contentDescription = "Mensaje" },
                    singleLine = true,
                    readOnly = enviando,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colores.onSurface),
                    cursorBrush = SolidColor(colores.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { if (puedeEnviar) onEnviar() }),
                    decorationBox = { campo ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (borrador.isEmpty()) {
                                Text(
                                    text = "Mensaje",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colores.onSurfaceVariant,
                                )
                            }
                            campo()
                        }
                    },
                )
            }
            IconButton(onClick = onEnviar, enabled = puedeEnviar) {
                if (enviando) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp).semantics { contentDescription = "Enviando mensaje" },
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Enviar mensaje",
                        tint = if (puedeEnviar) colores.primary else colores.outline,
                    )
                }
            }
        }
    }
}

@Composable
private fun MensajeBloqueado(esperaConfirmados: Boolean) {
    val colores = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
                tint = colores.primary,
            )
            Text(
                text = if (esperaConfirmados) "Aún no se activa" else "Chat bloqueado",
                style = MaterialTheme.typography.headlineSmall,
                color = colores.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (esperaConfirmados) {
                    "El chat estará disponible cuando se confirme el primer participante."
                } else "El estado del lobby impide abrir la conversación.",
                style = MaterialTheme.typography.bodyMedium,
                color = colores.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ChatCargando() {
    val colores = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Cargando conversación...",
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
private fun ChatError(onReintentar: () -> Unit, mensaje: String? = null) {
    val colores = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize(),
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
                    text = "Chat no disponible",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colores.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = mensaje ?: "No pudimos cargar los mensajes. Vuelve a intentarlo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colores.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(4.dp))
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

internal val mensajesChatDemo = listOf(
    MensajeChatUi("llegada", "Lucía", "¡Nos vemos en la puerta 2!\nEstá junto al kiosco.", LocalTime.of(18, 20), false, autorId = "lucia", organizador = true),
    MensajeChatUi("respuesta", "Tú", "¡Perfecto! Llego en 10 minutos.", LocalTime.of(18, 22), true),
)

internal val encuestaChatDemo = EncuestaChatUi(
    "equipo",
    "¿Qué llevamos para el equipo?",
    listOf(
        OpcionEncuestaUi("balon", "Balón", 3),
        OpcionEncuestaUi("petos", "Petos", 2),
        OpcionEncuestaUi("ambos", "Ambos", 3),
    ),
    opcionSeleccionadaId = "ambos",
)

@Composable
private fun ChatPreview(
    state: ChatUiState,
    darkTheme: Boolean = false,
    confirmados: Int = if (state == ChatUiState.Bloqueado) 0 else 8,
) {
    MyApplicationTheme(darkTheme = darkTheme) {
        AuroraBackground(modifier = Modifier.fillMaxSize()) {
            ChatScreen(
                state = state,
                tituloLobby = "Fútbol al caer la tarde",
                confirmados = confirmados,
                borrador = "",
                onBorradorChange = {},
                onEnviar = {},
                onVotar = { _, _ -> },
                onCompartirUbicacion = {},
                onReintentar = {},
                onVolver = {},
            )
        }
    }
}

@Preview(name = "Conversación Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun ConversacionClaroPreview() =
    ChatPreview(ChatUiState.Conversacion(mensajesChatDemo, listOf(encuestaChatDemo)), darkTheme = false)

@Preview(name = "Conversación Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ConversacionOscuroPreview() =
    ChatPreview(ChatUiState.Conversacion(mensajesChatDemo, listOf(encuestaChatDemo)), darkTheme = true)

@Preview(name = "Sin mensajes Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun SinMensajesClaroPreview() = ChatPreview(ChatUiState.SinMensajes, darkTheme = false)

@Preview(name = "Sin mensajes Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SinMensajesOscuroPreview() = ChatPreview(ChatUiState.SinMensajes, darkTheme = true)

@Preview(name = "Bloqueado Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun BloqueadoClaroPreview() = ChatPreview(ChatUiState.Bloqueado, darkTheme = false)

@Preview(name = "Bloqueado Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BloqueadoOscuroPreview() = ChatPreview(ChatUiState.Bloqueado, darkTheme = true)

@Preview(name = "Solo lectura Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun SoloLecturaClaroPreview() =
    ChatPreview(ChatUiState.SoloLectura(mensajesChatDemo, listOf(encuestaChatDemo)), darkTheme = false)

@Preview(name = "Solo lectura Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SoloLecturaOscuroPreview() =
    ChatPreview(ChatUiState.SoloLectura(mensajesChatDemo, listOf(encuestaChatDemo)), darkTheme = true)

@Preview(name = "Cargando Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun CargandoClaroPreview() = ChatPreview(ChatUiState.Cargando, darkTheme = false)

@Preview(name = "Cargando Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CargandoOscuroPreview() = ChatPreview(ChatUiState.Cargando, darkTheme = true)

@Preview(name = "Error Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun ErrorClaroPreview() = ChatPreview(ChatUiState.Error, darkTheme = false)

@Preview(name = "Error Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ErrorOscuroPreview() = ChatPreview(ChatUiState.Error, darkTheme = true)

@Preview(name = "Sin acceso", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun SinAccesoPreview() = ChatPreview(ChatUiState.SinAcceso)

@Preview(name = "Participando Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun ParticipandoClaroPreview() =
    ChatPreview(ChatUiState.Conversacion(mensajesChatDemo, listOf(encuestaChatDemo)), darkTheme = false, confirmados = 9)

@Preview(name = "Participando Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ParticipandoOscuroPreview() =
    ChatPreview(ChatUiState.Conversacion(mensajesChatDemo, listOf(encuestaChatDemo)), darkTheme = true, confirmados = 9)
