package com.example.vamospues

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalInspectionMode

object Config {
    val MODO_DEMO: Boolean = BuildConfig.DEBUG && BuildConfig.MODO_DEMO

    @Composable
    fun modoDemoEnUi(): Boolean = BuildConfig.DEBUG && (MODO_DEMO || LocalInspectionMode.current)
}

