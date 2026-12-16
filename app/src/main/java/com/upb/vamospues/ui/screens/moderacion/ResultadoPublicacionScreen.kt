package com.upb.vamospues.ui.screens.moderacion

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.upb.vamospues.Config
import com.upb.vamospues.model.enums.EstadoAnalisis
import com.upb.vamospues.ui.components.AuroraBackground
import com.upb.vamospues.ui.components.DemoEstadoSelector
import com.upb.vamospues.ui.theme.FullShape
import com.upb.vamospues.ui.theme.MyApplicationTheme

private const val LobbyDemoId = "lobby-1"
private const val TituloLobby = "Fútbol al caer la tarde"
private const val DetallesLobby = "Hoy, 19:00 · Cancha Los Pinos"

private enum class ResultadoModeracion(
    val estado: EstadoAnalisis,
    val etiquetaDemo: String,
    val icono: ImageVector,
    val titulo: String,
    val mensaje: String,
    val resumen: String,
    val accion: String,
) {
    EnRevision(
        EstadoAnalisis.PENDIENTE_REVISION,
        "Pendiente",
        Icons.Outlined.Shield,
        "En revisión",
        "Estamos revisando tu plan para mantener una comunidad segura. Aún no es visible.",
        "Pendiente de revisión humana",
        "Volver a Explorar",
    ),
    Publicado(
        EstadoAnalisis.APROBADO,
        "Aprobado",
        Icons.Outlined.CheckCircle,
        "¡Lobby publicado!",
        "$TituloLobby ya está visible. Quedan 2 lugares para completar el plan.",
        "Público · Principiante",
        "Ver lobby",
    ),
    Rechazado(
        EstadoAnalisis.RECHAZADO,
        "Rechazado",
        Icons.Outlined.ErrorOutline,
        "Lobby rechazado",
        "Motivo: la descripción promueve actividades que pueden causar daño.",
        "No se publicó en Explorar",
        "Editar lobby",
    ),
}

@Composable
fun ResultadoPublicacionScreen(
    estadoInicial: String = EstadoAnalisis.PENDIENTE_REVISION.name,
    onVolverExplorar: () -> Unit,
    onVerLobby: (String) -> Unit,
    onEditarLobby: (String) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    lobbyId: String = LobbyDemoId,
    tituloLobby: String? = null,
    resumenLobby: String? = null,
    motivoRechazo: String? = null,
    modoReal: Boolean = false,
) {
    var resultado by rememberSaveable(estadoInicial) {
        mutableStateOf(
            ResultadoModeracion.entries.firstOrNull { it.estado.name == estadoInicial }
                ?: ResultadoModeracion.EnRevision,
        )
    }
    val onAccion: () -> Unit = when (resultado) {
        ResultadoModeracion.EnRevision -> onVolverExplorar
        ResultadoModeracion.Publicado -> { { onVerLobby(lobbyId) } }
        ResultadoModeracion.Rechazado -> { { onEditarLobby(lobbyId) } }
    }
    VistaResultadoPublicacion(
        resultado = resultado,
        tituloLobby = tituloLobby,
        resumenLobby = resumenLobby,
        modoReal = modoReal,
        motivoRechazo = motivoRechazo,
        onAccion = onAccion,
        onBackClick = onBackClick,
        modifier = modifier,
        selectorDemo = {
            if (Config.MODO_DEMO) {
                DemoEstadoSelector(
                    estados = ResultadoModeracion.entries.map { it.etiquetaDemo },
                    estadoActual = resultado.etiquetaDemo,
                    onEstadoSelected = { etiqueta ->
                        resultado = ResultadoModeracion.entries.first { it.etiquetaDemo == etiqueta }
                    },
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VistaResultadoPublicacion(
    resultado: ResultadoModeracion,
    onAccion: () -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    selectorDemo: @Composable () -> Unit = {},
    tituloLobby: String? = null,
    resumenLobby: String? = null,
    motivoRechazo: String? = null,
    modoReal: Boolean = false,
) {
    val colores = MaterialTheme.colorScheme
    val colorEstado = when (resultado) {
        ResultadoModeracion.EnRevision -> colores.secondary
        ResultadoModeracion.Publicado -> colores.tertiary
        ResultadoModeracion.Rechazado -> colores.error
    }
    Scaffold(
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = colores.onSurface,
        topBar = {
            TopAppBar(
                title = { Text("Estado de publicación", style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    navigationIconContentColor = colorEstado,
                    titleContentColor = colores.onSurface,
                ),
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            selectorDemo()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 56.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = colores.primaryContainer,
                    contentColor = colores.onPrimaryContainer,
                    shape = FullShape,
                ) {
                    Text(
                        "MODERACIÓN",
                        modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                val mensajeReal = if (!modoReal) null else when (resultado) {
                    ResultadoModeracion.Rechazado -> motivoRechazo?.let { "Motivo: $it" } ?: "Esta revisión no registró un motivo."
                    ResultadoModeracion.Publicado -> "Tu lobby ya está publicado."
                    ResultadoModeracion.EnRevision -> null
                }
                MensajeModeracion(resultado, colorEstado, mensajeReal)
                Surface(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp),
                    color = colores.surface,
                    shape = MaterialTheme.shapes.large,
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(tituloLobby ?: TituloLobby, style = MaterialTheme.typography.titleMedium)
                        Text(resumenLobby ?: DetallesLobby, style = MaterialTheme.typography.bodyMedium)
                        Text(resultado.resumen, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Button(
                    onClick = onAccion,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = FullShape,
                ) {
                    Text(resultado.accion)
                }
            }
        }
    }
}

@Composable
private fun MensajeModeracion(resultado: ResultadoModeracion, colorEstado: Color, mensaje: String?) {
    val colores = MaterialTheme.colorScheme
    val publicado = resultado == ResultadoModeracion.Publicado
    val fondo = if (publicado) {
        Modifier
            .clip(MaterialTheme.shapes.extraLarge)
            .background(Brush.horizontalGradient(listOf(colores.secondaryContainer, colores.tertiaryContainer)))
            .padding(24.dp)
    } else {
        Modifier.padding(top = 4.dp)
    }

    Column(
        modifier = Modifier.fillMaxWidth().then(fondo),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (publicado) 16.dp else 12.dp),
    ) {
        Icon(
            imageVector = resultado.icono,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = if (publicado) colores.primary else colorEstado,
        )
        Text(
            resultado.titulo,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Text(
            mensaje ?: resultado.mensaje,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun VistaPreviaModeracion(resultado: ResultadoModeracion) {
    MyApplicationTheme {
        AuroraBackground(Modifier.fillMaxSize()) {
            VistaResultadoPublicacion(resultado, onAccion = {}, onBackClick = {})
        }
    }
}

@Preview(name = "En revisión · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "En revisión · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun ResultadoPublicacionScreenPreview() = VistaPreviaModeracion(ResultadoModeracion.EnRevision)

@Preview(name = "Publicado · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "Publicado · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ResultadoPublicadoPreview() = VistaPreviaModeracion(ResultadoModeracion.Publicado)

@Preview(name = "Rechazado · Claro", widthDp = 360, heightDp = 760)
@Preview(name = "Rechazado · Oscuro", widthDp = 360, heightDp = 760, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ResultadoRechazadoPreview() = VistaPreviaModeracion(ResultadoModeracion.Rechazado)
