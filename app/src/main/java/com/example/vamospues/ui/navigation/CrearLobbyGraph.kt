package com.example.vamospues.ui.navigation

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.vamospues.Config
import com.example.vamospues.ui.screens.crearlobby.CrearLobbyViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.example.vamospues.model.enums.EstadoAnalisis
import com.example.vamospues.ui.screens.crearlobby.CrearLobbyScreen

fun NavGraphBuilder.crearLobbyGraph(onModeracion: (String) -> Unit, onVolver: (() -> Unit)? = null) {
    composable(Rutas.CREAR_LOBBY) {
        val regreso = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        if (!Config.modoDemoEnUi()) {
            val vm: CrearLobbyViewModel = viewModel(factory = CrearLobbyViewModel.factory(LocalContext.current))
            val state by vm.uiState.collectAsStateWithLifecycle()
            LaunchedEffect(state.lobbyCreadoId) {
                state.lobbyCreadoId?.let { id ->
                    vm.consumirLobbyCreado()
                    onModeracion(id)
                }
            }
            CrearLobbyScreen(
                onBackClick = onVolver ?: { regreso?.onBackPressed(); Unit },
                onPublishSuccess = {},
                onPublicar = vm::publicarBorrador,
                onEditar = vm::editar,
                publicacion = state,
            )
            return@composable
        }
        CrearLobbyScreen(
            onBackClick = onVolver ?: { regreso?.onBackPressed(); Unit },
            onPublishSuccess = { onModeracion(EstadoAnalisis.PENDIENTE_REVISION.name) }
        )
    }
}
