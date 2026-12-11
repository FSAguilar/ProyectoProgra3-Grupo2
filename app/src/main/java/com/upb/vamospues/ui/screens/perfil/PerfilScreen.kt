package com.upb.vamospues.ui.screens.perfil

import android.content.res.Configuration
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.upb.vamospues.data.FakeData
import com.upb.vamospues.data.mappers.aResumenLocal
import com.upb.vamospues.model.ResumenLobby
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.model.enums.EstadoParticipacion
import com.upb.vamospues.model.estado.Activo
import com.upb.vamospues.model.estado.Bloqueado
import com.upb.vamospues.model.estado.EnProceso
import com.upb.vamospues.model.estado.Finalizado
import com.upb.vamospues.model.estado.Lleno
import com.upb.vamospues.model.estado.PendienteModeracion
import com.upb.vamospues.ui.components.AuroraBackground
import com.upb.vamospues.ui.components.ExpressiveHeader
import com.upb.vamospues.ui.theme.FullShape
import com.upb.vamospues.ui.theme.MyApplicationTheme
import com.upb.vamospues.ui.theme.honeyMistColors
import java.time.format.DateTimeFormatter
import java.util.Locale

private val fechaHistorial = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("es"))
private val AltoEsqueleto = 120.dp
private const val OpacidadKarmaSunrise = 0.92f
private const val OpacidadEsqueleto = 0.65f

@Composable
fun PerfilScreen(
    state: PerfilUiState,
    onReintentar: () -> Unit,
    onAdmin: (() -> Unit)? = null,
    selectorDemo: (@Composable () -> Unit)? = null,
    onVolver: (() -> Unit)? = null,
    mostrarMedallasDemo: Boolean = true,
    gestionLocal: (@Composable () -> Unit)? = null,
    onCerrarSesion: (() -> Unit)? = null,
    textoAdmin: String = "Panel de administración",
) {
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val accionVolver: () -> Unit = onVolver ?: { backDispatcher?.onBackPressed() }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            ExpressiveHeader(
                titulo = "Mi perfil",
                onVolver = accionVolver,
                actions = {
                    // Disponible en cualquier estado (contenido, cargando o error).
                    if (onCerrarSesion != null) {
                        IconButton(onClick = onCerrarSesion) {
                            Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = "Cerrar sesión")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (state) {
                    is PerfilUiState.Contenido ->
                        ContenidoPerfil(state, onAdmin, textoAdmin, mostrarMedallasDemo, gestionLocal)
                    PerfilUiState.Cargando -> PerfilCargando()
                    PerfilUiState.Error -> PerfilError(onReintentar)
                }
            }
            selectorDemo?.invoke()
        }
    }
}

@Composable
private fun ContenidoPerfil(
    state: PerfilUiState.Contenido,
    onAdmin: (() -> Unit)?,
    textoAdmin: String,
    mostrarMedallasDemo: Boolean,
    gestionLocal: (@Composable () -> Unit)?,
) {
    val colores = MaterialTheme.colorScheme
    val extras = MaterialTheme.honeyMistColors

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 16.dp),
    ) {
        item {
            Identidad(state.usuario)
            Spacer(Modifier.height(16.dp))
            TarjetaKarma(state.usuario.reputacionKarma)
            Spacer(Modifier.height(12.dp))
            EstadoDeCuenta(state.estadoCuenta)
            gestionLocal?.invoke()
            if (mostrarMedallasDemo) {
                Spacer(Modifier.height(20.dp))
                Text(
                    text = "Medallas",
                    style = MaterialTheme.typography.titleMedium,
                    color = colores.onSurface,
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Medalla(
                        etiqueta = "Asistente\npuntual",
                        fondo = colores.secondaryContainer,
                        contenido = colores.onSecondaryContainer,
                        modifier = Modifier.weight(1f),
                    )
                    Medalla(
                        etiqueta = "Organizador\nconfiable",
                        fondo = extras.accentBlue,
                        contenido = extras.onAccentBlue,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "Historial de lobbies",
                style = MaterialTheme.typography.titleMedium,
                color = colores.onSurface,
            )
            Spacer(Modifier.height(12.dp))
        }
        if (state.historial.isEmpty()) {
            item {
                Text(
                    text = "Aún no has participado en un lobby.\nTus próximos planes aparecerán aquí.",
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colores.onSurfaceVariant,
                )
            }
        } else {
            items(state.historial, key = { it.id }) { lobby ->
                LobbyHistorial(lobby)
                Spacer(Modifier.height(8.dp))
            }
        }
        if (onAdmin != null) {
            item {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onAdmin,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = FullShape,
                ) {
                    Text(text = textoAdmin, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun Identidad(usuario: Usuario) {
    val colores = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.AccountCircle,
            contentDescription = null,
            modifier = Modifier.size(56.dp),
            tint = colores.primary,
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = usuario.nombre,
                style = MaterialTheme.typography.headlineSmall,
                color = colores.onSurface,
            )
            Text(
                text = "Mi perfil · VamosPues",
                style = MaterialTheme.typography.bodySmall,
                color = colores.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TarjetaKarma(reputacionKarma: Int) {
    val colores = MaterialTheme.colorScheme
    val karmaBrush = Brush.linearGradient(
        colors = listOf(
            colores.primaryContainer.copy(alpha = OpacidadKarmaSunrise),
            colores.secondaryContainer.copy(alpha = OpacidadKarmaSunrise),
        ),
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = Color.Transparent,
        border = BorderStroke(1.dp, colores.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(karmaBrush)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = colores.surface.copy(alpha = 0.45f),
                modifier = Modifier.size(52.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$reputacionKarma",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colores.onPrimaryContainer,
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Karma",
                    style = MaterialTheme.typography.titleMedium,
                    color = colores.onPrimaryContainer,
                )
                Text(
                    text = "Cada encuentro cuenta.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colores.onPrimaryContainer,
                )
            }
        }
    }
}

/** Tarjeta de estado de cuenta; también la usa el aviso de cuenta restringida del flujo de acceso. */
@Composable
internal fun EstadoDeCuenta(estado: EstadoCuenta) {
    val colores = MaterialTheme.colorScheme
    val (titulo, mensaje) = when (estado) {
        EstadoCuenta.ACTIVA -> "Cuenta activa" to
            "Puedes crear lobbies y participar en los planes de la comunidad."
        EstadoCuenta.SUSPENDIDA -> "Cuenta suspendida" to
            "No puedes crear ni unirte a lobbies mientras dure la suspensión."
        EstadoCuenta.BANEADA -> "Cuenta baneada" to
            "Tu acceso fue retirado por incumplir las normas de seguridad."
    }
    val (fondo, contenido, icono) = when (estado) {
        EstadoCuenta.ACTIVA -> Triple(
            colores.tertiaryContainer,
            colores.onTertiaryContainer,
            Icons.Outlined.Check,
        )
        EstadoCuenta.SUSPENDIDA -> Triple(
            colores.secondaryContainer,
            colores.onSecondaryContainer,
            Icons.Outlined.Shield,
        )
        EstadoCuenta.BANEADA -> Triple(
            colores.errorContainer,
            colores.onErrorContainer,
            Icons.Outlined.Shield,
        )
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = fondo,
        contentColor = contenido,
        border = BorderStroke(1.dp, colores.outlineVariant.copy(alpha = 0.4f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = contenido,
                )
                Text(
                    text = titulo,
                    style = MaterialTheme.typography.titleMedium,
                    color = contenido,
                )
            }
            Text(
                text = mensaje,
                style = MaterialTheme.typography.bodyMedium,
                color = contenido,
            )
        }
    }
}

@Composable
private fun Medalla(
    etiqueta: String,
    fondo: Color,
    contenido: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = fondo,
        contentColor = contenido,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Outlined.StarBorder,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = contenido,
            )
            Text(
                text = etiqueta,
                style = MaterialTheme.typography.labelSmall,
                color = contenido,
            )
        }
    }
}

@Composable
private fun LobbyHistorial(lobby: ResumenLobby) {
    val colores = MaterialTheme.colorScheme
    val estado = when (lobby.estado) {
        is PendienteModeracion -> "Pendiente de moderación"
        is Activo -> "Activo"
        is Lleno -> "Lleno"
        is EnProceso -> "En proceso"
        is Finalizado -> "Finalizado"
        is Bloqueado -> "Bloqueado"
    }
    val rol = when {
        lobby.checkInPropio == true -> "Asististe"
        lobby.esOrganizador == true -> "Organizaste"
        else -> when (lobby.estadoParticipacion) {
            EstadoParticipacion.CONFIRMADA -> "Participación confirmada"
            EstadoParticipacion.PENDIENTE -> "Participación pendiente"
            EstadoParticipacion.RECHAZADA -> "Participación rechazada"
            EstadoParticipacion.CANCELADA -> "Participación cancelada"
            null -> null
        }
    }
    val fecha = lobby.fechaHora.format(fechaHistorial).trimEnd('.')
    Surface(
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
                text = listOfNotNull(fecha, estado, rol).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = colores.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PerfilCargando() {
    val colores = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 16.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Cargando tu perfil...",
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
private fun PerfilError(onReintentar: () -> Unit) {
    val colores = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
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
                    text = "No pudimos cargar tu perfil",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = colores.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Revisa la conexión. Tus datos no se han perdido.",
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

internal fun perfilDe(usuario: Usuario): PerfilUiState.Contenido {
    val historial = FakeData.lobbies.filter { lobby ->
        lobby.organizador.id == usuario.id || lobby.participaciones.any { it.participante.id == usuario.id }
    }.sortedByDescending { it.fechaHora }
    return PerfilUiState.Contenido(usuario, historial.map { it.aResumenLocal(usuario.id) })
}

@Composable
private fun PerfilPreview(
    state: PerfilUiState,
    admin: Boolean = false,
    darkTheme: Boolean = false,
    conSesion: Boolean = false,
) {
    MyApplicationTheme(darkTheme = darkTheme) {
        AuroraBackground(modifier = Modifier.fillMaxSize()) {
            PerfilScreen(
                state = state,
                onReintentar = {},
                onAdmin = if (admin) ({}) else null,
                onVolver = {},
                mostrarMedallasDemo = !conSesion,
                onCerrarSesion = if (conSesion) ({}) else null,
                textoAdmin = if (conSesion) "Revisar publicaciones" else "Panel de administración",
            )
        }
    }
}

@Preview(name = "Sesión real Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun SesionRealClaroPreview() =
    PerfilPreview(perfilDe(FakeData.usuarioActual), darkTheme = false, conSesion = true)

@Preview(name = "Sesión real revisor Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SesionRevisorOscuroPreview() =
    PerfilPreview(perfilDe(FakeData.administrador), admin = true, darkTheme = true, conSesion = true)

@Preview(name = "Activa Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun ActivaClaroPreview() = PerfilPreview(perfilDe(FakeData.usuarioActual), darkTheme = false)

@Preview(name = "Activa Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ActivaOscuroPreview() = PerfilPreview(perfilDe(FakeData.usuarioActual), darkTheme = true)

@Preview(name = "Sin historial Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun SinHistorialClaroPreview() =
    PerfilPreview(PerfilUiState.Contenido(FakeData.usuarioActual, emptyList()), darkTheme = false)

@Preview(name = "Sin historial Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SinHistorialOscuroPreview() =
    PerfilPreview(PerfilUiState.Contenido(FakeData.usuarioActual, emptyList()), darkTheme = true)

@Preview(name = "Suspendida Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun SuspendidaClaroPreview() = PerfilPreview(perfilDe(FakeData.usuarioSuspendido), darkTheme = false)

@Preview(name = "Suspendida Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SuspendidaOscuroPreview() = PerfilPreview(perfilDe(FakeData.usuarioSuspendido), darkTheme = true)

@Preview(name = "Baneada Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun BaneadaClaroPreview() = PerfilPreview(perfilDe(FakeData.usuarioBaneado), darkTheme = false)

@Preview(name = "Baneada Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BaneadaOscuroPreview() = PerfilPreview(perfilDe(FakeData.usuarioBaneado), darkTheme = true)

@Preview(name = "Cargando Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun CargandoClaroPreview() = PerfilPreview(PerfilUiState.Cargando, darkTheme = false)

@Preview(name = "Cargando Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CargandoOscuroPreview() = PerfilPreview(PerfilUiState.Cargando, darkTheme = true)

@Preview(name = "Error Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun ErrorClaroPreview() = PerfilPreview(PerfilUiState.Error, darkTheme = false)

@Preview(name = "Error Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ErrorOscuroPreview() = PerfilPreview(PerfilUiState.Error, darkTheme = true)

@Preview(name = "Admin Claro", widthDp = 360, heightDp = 696, showBackground = true)
@Composable
private fun AdminClaroPreview() = PerfilPreview(perfilDe(FakeData.administrador), admin = true, darkTheme = false)

@Preview(name = "Admin Oscuro", widthDp = 360, heightDp = 696, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun AdminOscuroPreview() = PerfilPreview(perfilDe(FakeData.administrador), admin = true, darkTheme = true)
