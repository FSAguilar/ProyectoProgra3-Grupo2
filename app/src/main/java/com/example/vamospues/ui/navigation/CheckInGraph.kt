package com.example.vamospues.ui.navigation

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.vamospues.ui.screens.checkin.CheckInScreen

fun NavGraphBuilder.checkInGraph(onVolver: (() -> Unit)? = null) {
    composable(
        route = Rutas.CHECKIN,
        arguments = listOf(navArgument(Rutas.ARG_LOBBY_ID) { type = NavType.StringType }),
    ) { entrada ->
        val lobbyId = entrada.arguments?.getString(Rutas.ARG_LOBBY_ID).orEmpty()
        val regreso = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
        CheckInScreen(lobbyId = lobbyId, onVolver = onVolver ?: { regreso?.onBackPressed(); Unit })
    }
}
