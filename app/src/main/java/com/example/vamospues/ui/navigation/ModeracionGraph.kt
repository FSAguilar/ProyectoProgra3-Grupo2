package com.example.vamospues.ui.navigation

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.vamospues.Config
import com.example.vamospues.ui.screens.detalle.DetalleViewModel
import com.example.vamospues.ui.screens.detalle.DetalleUiState
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.vamospues.ui.screens.moderacion.ResultadoPublicacionScreen

fun NavGraphBuilder.moderacionGraph(
    onVolverExplorar: () -> Unit = {},
    onVerLobby: (String) -> Unit = {},
    onEditarLobby: (String) -> Unit = {},
    onVolver: (() -> Unit)? = null,
) {
    composable(
        route = Rutas.MODERACION,
        arguments = listOf(navArgument(Rutas.ARG_LOBBY_ID) { type = NavType.StringType }),
    ) { entrada ->
        val argumento = entrada.arguments?.getString(Rutas.ARG_LOBBY_ID).orEmpty()
        val regreso = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        val volver = onVolver ?: { regreso?.onBackPressed(); Unit }
        var titulo: String? = null
        var resumen: String? = null
        val estado = if (Config.modoDemoEnUi()) {
            argumento
        } else {
            val vm: DetalleViewModel = viewModel(factory = DetalleViewModel.factory(LocalContext.current))
            LaunchedEffect(argumento) { vm.cargar(argumento) }
            val state by vm.uiState.collectAsStateWithLifecycle()
            when (val actual = state) {
                DetalleUiState.Cargando -> {
                    DestinoProvisional("Cargando estado de publicación…")
                    return@composable
                }
                is DetalleUiState.Error -> {
                    DestinoProvisional(actual.mensaje ?: "Lobby no disponible")
                    return@composable
                }
                is DetalleUiState.Contenido -> {
                    titulo = actual.lobby.titulo
                    resumen = actual.lobby.resumen
                    when (actual.lobbyPersistido?.resumen?.estado) {
                    is com.example.vamospues.model.estado.PendienteModeracion -> "PENDIENTE_REVISION"
                    is com.example.vamospues.model.estado.Bloqueado -> "RECHAZADO"
                    else -> "APROBADO"
                    }
                }
            }
        }
        val snackbar = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        androidx.compose.foundation.layout.Box {
        ResultadoPublicacionScreen(
            estadoInicial = estado,
            tituloLobby = titulo,
            resumenLobby = resumen,
            lobbyId = if (Config.modoDemoEnUi()) "lobby-1" else argumento,
            onVolverExplorar = onVolverExplorar,
            onVerLobby = onVerLobby,
            onEditarLobby = if (Config.modoDemoEnUi()) onEditarLobby else {
                { _ -> scope.launch { snackbar.showSnackbar("Los lobbies rechazados todavía no se pueden editar.") }; Unit }
            },
            onBackClick = volver
        )
        SnackbarHost(snackbar, modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter))
        }
    }
}
