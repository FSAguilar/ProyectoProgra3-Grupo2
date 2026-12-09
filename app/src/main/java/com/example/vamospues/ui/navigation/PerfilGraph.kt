package com.example.vamospues.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.vamospues.ui.screens.perfil.IdentidadPruebaViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.example.vamospues.BuildConfig
import com.example.vamospues.Config
import com.example.vamospues.data.FakeData
import com.example.vamospues.data.ID_REVISOR_DE_PRUEBA
import com.example.vamospues.ui.components.DemoEstadoSelector
import com.example.vamospues.ui.screens.perfil.PerfilScreen
import com.example.vamospues.ui.screens.perfil.PerfilUiState
import com.example.vamospues.ui.screens.perfil.perfilDe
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

fun NavGraphBuilder.perfilGraph(onAdmin: () -> Unit) {
    composable(Rutas.PERFIL) { PerfilDestino(onAdmin) }
}

@Composable
private fun PerfilDestino(onAdmin: () -> Unit) {
    val demo = Config.modoDemoEnUi()
    if (!demo) {
        if (!BuildConfig.DEBUG) {
            DestinoProvisional("Los perfiles remotos de prueba solo están disponibles en DEBUG.")
            return
        }
        val vm: IdentidadPruebaViewModel = viewModel(factory = IdentidadPruebaViewModel.factory(LocalContext.current))
        val perfil by vm.perfil.collectAsStateWithLifecycle()
        val usuario by vm.usuario.collectAsStateWithLifecycle()
        val error by vm.error.collectAsStateWithLifecycle()
        var mostrarInvitacion by rememberSaveable(usuario?.id) { mutableStateOf(false) }
        var lobbyId by rememberSaveable(usuario?.id) { mutableStateOf("") }
        var invitacion by rememberSaveable(usuario?.id) { mutableStateOf("") }
        val gestion: @Composable () -> Unit = {
            Text("Selecciona un perfil remoto de prueba para esta sesión.")
            error?.let { Text(it) }
            TextButton(onClick = { vm.seleccionar(1) }) { Text("Perfil de prueba 1") }
            TextButton(onClick = { vm.seleccionar(2) }) { Text("Perfil de prueba 2") }
            TextButton(onClick = { vm.seleccionar(3) }) { Text("Elegir revisor de prueba") }
            if (usuario?.id == ID_REVISOR_DE_PRUEBA) {
                TextButton(onClick = onAdmin) { Text("Revisar publicaciones") }
            }
            TextButton(onClick = vm::salir) { Text("Quitar selección") }
            if (usuario != null) TextButton(onClick = { mostrarInvitacion = true }) { Text("Usar invitación") }
        }
        val perfilActual = perfil
        if (usuario == null || perfilActual == null) {
            DestinoProvisional("Identidad remota de prueba") { gestion() }
        } else {
            val estadoVisible = if (perfilActual is PerfilUiState.Contenido && perfilActual.usuario.id != usuario?.id) {
                PerfilUiState.Cargando
            } else perfilActual
            if (estadoVisible == PerfilUiState.Error) {
                DestinoProvisional("No se pudo cargar el historial.") {
                    TextButton(onClick = vm::reintentarPerfil) { Text("Reintentar") }
                    gestion()
                }
            } else {
                PerfilScreen(estadoVisible, onReintentar = vm::reintentarPerfil, mostrarMedallasDemo = false, gestionLocal = gestion)
            }
        }
        if (mostrarInvitacion && usuario != null) {
            AlertDialog(
                onDismissRequest = { mostrarInvitacion = false },
                title = { Text("Usar invitación") },
                text = {
                    Column {
                        OutlinedTextField(lobbyId, { lobbyId = it }, label = { Text("ID del lobby") }, singleLine = true)
                        OutlinedTextField(invitacion, { invitacion = it }, label = { Text("Código de invitación") }, singleLine = true)
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            vm.usarInvitacion(lobbyId.trim(), invitacion.trim())
                            mostrarInvitacion = false
                            invitacion = ""
                        },
                        enabled = lobbyId.isNotBlank() && invitacion.isNotBlank(),
                    ) { Text("Enviar") }
                },
                dismissButton = { TextButton(onClick = { mostrarInvitacion = false }) { Text("Cancelar") } },
            )
        }
        return
    }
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
        onAdmin = onAdmin.takeIf { demo && variante == VariantePerfil.ADMIN },
        selectorDemo = if (demo) {
            {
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
            }
        } else null,
    )
}
