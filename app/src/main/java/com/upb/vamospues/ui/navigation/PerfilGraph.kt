package com.upb.vamospues.ui.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.upb.vamospues.Config
import com.upb.vamospues.data.FakeData
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.ui.components.DemoEstadoSelector
import com.upb.vamospues.ui.screens.perfil.PerfilScreen
import com.upb.vamospues.ui.screens.perfil.PerfilUiState
import com.upb.vamospues.ui.screens.perfil.PerfilViewModel
import com.upb.vamospues.ui.screens.perfil.perfilDe
import com.upb.vamospues.ui.theme.FullShape
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

private enum class VariantePerfil(val etiqueta: String) {
    ACTIVA("Activa"),
    SIN_HISTORIAL("Sin historial"),
    SUSPENDIDA("Suspendida"),
    BANEADA("Baneada"),
    CARGANDO("Cargando"),
    ERROR("Error"),
    ADMIN("Admin"),
}

/**
 * Perfil. Con sesión real muestra la cuenta autenticada (no hay selector de identidades) y su
 * historial; en modo demo conserva las variantes de FakeData.
 *
 * @param usuarioSesion perfil privado validado de la sesión; decide si se ofrece la cola de revisión.
 * @param onCerrarSesion salida de la cuenta. La raíz desmonta el grafo protegido al cerrar sesión.
 */
fun NavGraphBuilder.perfilGraph(
    onAdmin: () -> Unit,
    usuarioSesion: Usuario? = null,
    onCerrarSesion: (() -> Unit)? = null,
) {
    composable(Rutas.PERFIL) {
        if (Config.modoDemoEnUi()) {
            PerfilDemo(onAdmin, onCerrarSesion)
        } else {
            PerfilAutenticado(onAdmin, usuarioSesion, onCerrarSesion)
        }
    }
}

@Composable
private fun PerfilAutenticado(
    onAdmin: () -> Unit,
    usuarioSesion: Usuario?,
    onCerrarSesion: (() -> Unit)?,
) {
    val vm: PerfilViewModel = viewModel(factory = PerfilViewModel.factory(LocalContext.current))
    val perfil by vm.perfil.collectAsStateWithLifecycle()
    val usuario by vm.usuario.collectAsStateWithLifecycle()
    val mensaje by vm.mensaje.collectAsStateWithLifecycle()
    val invitacionEnCurso by vm.invitacionEnCurso.collectAsStateWithLifecycle()
    // El diálogo y sus campos se reinician si cambia la cuenta.
    var mostrarInvitacion by rememberSaveable(usuario?.id) { mutableStateOf(false) }
    var lobbyId by rememberSaveable(usuario?.id) { mutableStateOf("") }
    var codigo by rememberSaveable(usuario?.id) { mutableStateOf("") }

    PerfilScreen(
        state = perfil,
        onReintentar = vm::reintentar,
        onAdmin = onAdmin.takeIf { usuarioSesion?.puedeAccederRevision() == true },
        textoAdmin = "Revisar publicaciones",
        mostrarMedallasDemo = false,
        onCerrarSesion = onCerrarSesion,
        gestionLocal = {
            Spacer(Modifier.height(16.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                mensaje?.let {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                }
                OutlinedButton(
                    onClick = {
                        vm.descartarMensaje()
                        mostrarInvitacion = true
                    },
                    enabled = !invitacionEnCurso,
                    shape = FullShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) { Text(if (invitacionEnCurso) "Enviando invitación…" else "Usar invitación") }
            }
        },
    )

    if (mostrarInvitacion && usuario != null) {
        AlertDialog(
            onDismissRequest = { mostrarInvitacion = false },
            title = { Text("Usar invitación") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(lobbyId, { lobbyId = it }, label = { Text("ID del lobby") }, singleLine = true)
                    OutlinedTextField(codigo, { codigo = it }, label = { Text("Código de invitación") }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.usarInvitacion(lobbyId, codigo)
                        mostrarInvitacion = false
                        codigo = ""
                    },
                    enabled = lobbyId.isNotBlank() && codigo.isNotBlank(),
                ) { Text("Enviar") }
            },
            dismissButton = { TextButton(onClick = { mostrarInvitacion = false }) { Text("Cancelar") } },
        )
    }
}

@Composable
private fun PerfilDemo(onAdmin: () -> Unit, onCerrarSesion: (() -> Unit)?) {
    var variante by rememberSaveable { mutableStateOf(VariantePerfil.ACTIVA) }
    var ultimoContenido by rememberSaveable { mutableStateOf(VariantePerfil.ACTIVA) }
    var reintentando by rememberSaveable { mutableStateOf(false) }
    val state = remember(variante) {
        when (variante) {
            VariantePerfil.ACTIVA -> perfilDe(FakeData.usuarioActual)
            VariantePerfil.SIN_HISTORIAL -> PerfilUiState.Contenido(FakeData.usuarioActual, emptyList())
            VariantePerfil.SUSPENDIDA -> perfilDe(FakeData.usuarioSuspendido)
            VariantePerfil.BANEADA -> perfilDe(FakeData.usuarioBaneado)
            VariantePerfil.CARGANDO -> PerfilUiState.Cargando
            VariantePerfil.ERROR -> PerfilUiState.Error
            VariantePerfil.ADMIN -> perfilDe(FakeData.administrador)
        }
    }

    LaunchedEffect(reintentando) {
        if (reintentando) {
            delay(850.milliseconds)
            variante = ultimoContenido
            reintentando = false
        }
    }

    PerfilScreen(
        state = state,
        onReintentar = {
            variante = VariantePerfil.CARGANDO
            reintentando = true
        },
        onAdmin = onAdmin.takeIf { variante == VariantePerfil.ADMIN },
        onCerrarSesion = onCerrarSesion,
        selectorDemo = {
            DemoEstadoSelector(
                estados = VariantePerfil.entries.map { it.etiqueta },
                estadoActual = variante.etiqueta,
                onEstadoSelected = { etiqueta ->
                    reintentando = false
                    val seleccionada = VariantePerfil.entries.first { it.etiqueta == etiqueta }
                    if (seleccionada != VariantePerfil.CARGANDO && seleccionada != VariantePerfil.ERROR) {
                        ultimoContenido = seleccionada
                    }
                    variante = seleccionada
                },
            )
        },
    )
}
