package com.upb.vamospues.ui.screens.chat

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
private const val OpacidadBurbujaEnviada = 0.94f
private const val OpacidadBannerSoloLectura = 0.65f
private const val OpacidadEsqueleto = 0.65f

@Composable
fun ChatScreen(
    state: ChatUiState,
    tituloLobby: String,
    confirmados: Int,
    minimoConfirmados: Int,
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
        Column(Modifier.fillMaxSize().padding(padding)) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                when (state) {
                    ChatUiState.Cargando -> ChatCargando()
                    ChatUiState.Error -> ChatError(onReintentar, errorActualizacion)
                    ChatUiState.SinAcceso -> ChatError(onReintentar, "No tienes acceso a esta conversación.")
                    ChatUiState.Bloqueado -> {
                        Banner(
                            titulo = tituloLobby,
                            texto = if (esperaConfirmados) "$confirmados confirmados · Se activa con $minimoConfirmados"
                                else "Chat bloqueado",
                            icono = Icons.Outlined.Lock,
                        )
                        MensajeBloqueado(minimoConfirmados, esperaConfirmados)
                    }
                    ChatUiState.SinMensajes -> {
                        BannerDisponible(tituloLobby, confirmados, minimoConfirmados)
                        Box(
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            EstadoVacioCard(
                                titulo = "Todo listo para conversar",
                                mensaje = "Sé la primera persona en escribir. Coordinen aquí los detalles del encuentro.",
                            )
                        }
                        EntradaMensaje(false, borrador, onBorradorChange, onEnviar, onCompartirUbicacion, enviando)
                    }
                    is ChatUiState.Conversacion -> {
                        BannerDisponible(tituloLobby, confirmados, minimoConfirmados)
                        Conversacion(
                            mensajes = state.mensajes,
                            encuestas = state.encuestas,
                            soloLectura = false,
                            onVotar = onVotar,
                            modifier = Modifier.weight(1f),
                            cargarAnteriores = onCargarAnteriores,
                            cargandoAnteriores = cargandoAnteriores,
                        )
                        EntradaMensaje(false, borrador, onBorradorChange, onEnviar, onCompartirUbicacion, enviando)
                    }
                    is ChatUiState.SoloLectura -> {
                        Banner(
                            titulo = "Solo lectura · Lobby finalizado",
                            texto = "Puedes consultar la conversación",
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
private fun BannerDisponible(titulo: String, confirmados: Int, minimo: Int) {
    Banner(titulo, "$confirmados confirmados · Mínimo: $minimo", Icons.Outlined.Groups)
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
        modifier = modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
        reverseLayout = true,
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.Top),
        contentPadding = PaddingValues(vertical = 16.dp),
    ) {
        items(encuestas.asReversed(), key = { "encuesta-${it.id}" }) {
            Encuesta(it, soloLectura, onVotar)
        }
        dias.forEach { (fecha, mensajesDelDia) ->
            items(mensajesDelDia.asReversed(), key = { "mensaje-${it.id}" }) { Burbuja(it) }
            item(key = "dia-$fecha") {
                val dia = when (fecha) {
                    null -> "HOY · ${mensajesDelDia.first().hora.format(formatoHora)}"
                    LocalDate.now() -> "HOY"
                    else -> fecha.format(formatoDia)
                }
                Text(
                    text = dia,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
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

@Composable
private fun Burbuja(mensaje: MensajeChatUi) {
    val colores = MaterialTheme.colorScheme
    val fondo = if (mensaje.esPropio) {
        colores.primaryContainer.copy(alpha = OpacidadBurbujaEnviada)
    } else {
        colores.surface
    }
    val borde = if (mensaje.esPropio) null else BorderStroke(1.dp, colores.outlineVariant.copy(alpha = 0.5f))
    val colorAutor = if (mensaje.esPropio) colores.onPrimaryContainer else colores.primary
    val colorTexto = if (mensaje.esPropio) colores.onPrimaryContainer else colores.onSurface

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (mensaje.esPropio) Alignment.CenterEnd else Alignment.CenterStart,
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(if (mensaje.esPropio) 0.83f else 0.9f),
            color = fondo,
            shape = MaterialTheme.shapes.medium,
            border = borde,
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = if (mensaje.esPropio || mensaje.fecha != null) {
                        "${mensaje.autor} · ${mensaje.hora.format(formatoHora)}"
                    } else mensaje.autor,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorAutor,
                )
                Text(
                    text = mensaje.texto,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorTexto,
                )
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
        shape = FullShape,
        color = colores.surface,
        border = BorderStroke(1.dp, colores.outlineVariant),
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
private fun MensajeBloqueado(minimoConfirmados: Int, esperaConfirmados: Boolean) {
    val colores = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize().padding(bottom = 48.dp),
        contentAlignment = Alignment.Center,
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
                text = "Aún no se activa",
                style = MaterialTheme.typography.headlineSmall,
                color = colores.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = if (esperaConfirmados) {
                    "El chat estará disponible cuando el lobby alcance $minimoConfirmados personas confirmadas."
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
    MensajeChatUi("llegada", "Lucía · organizadora", "¡Nos vemos en la puerta 2!\nEstá junto al kiosco.", LocalTime.of(18, 20), false),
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
    confirmados: Int = if (state == ChatUiState.Bloqueado) 4 else 8,
) {
    MyApplicationTheme(darkTheme = darkTheme) {
        AuroraBackground(modifier = Modifier.fillMaxSize()) {
            ChatScreen(
                state = state,
                tituloLobby = "Fútbol al caer la tarde",
                confirmados = confirmados,
                minimoConfirmados = 6,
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
