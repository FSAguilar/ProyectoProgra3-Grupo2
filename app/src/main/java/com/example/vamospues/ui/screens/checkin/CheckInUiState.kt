package com.example.vamospues.ui.screens.checkin

import android.graphics.Bitmap
import java.time.LocalDate
import java.time.LocalDateTime

enum class CheckInUiState {
    ORGANIZADOR,
    ASISTENTE,
    QR_CADUCADO,
    VALIDANDO_GPS,
    ERROR_GPS,
    FUERA_DEL_AREA,
    ASISTENCIA_CONFIRMADA,
}

sealed interface QrCheckInUiState {
    data object Inactivo : QrCheckInUiState
    data object Cargando : QrCheckInUiState
    data class Listo(val bitmap: Bitmap) : QrCheckInUiState
    data class Error(val mensaje: String) : QrCheckInUiState
}

data class CheckInLobbyInfo(
    val id: String,
    val titulo: String,
    val fechaHora: LocalDateTime,
    val nombreLugar: String,
)

data class CheckInPantallaState(
    val cargandoLobby: Boolean = true,
    val lobby: CheckInLobbyInfo? = null,
    val errorLobby: String? = null,
    val state: CheckInUiState = CheckInUiState.ASISTENTE,
    val accesoPermitido: Boolean = false,
    val esOrganizador: Boolean = false,
    val qrState: QrCheckInUiState = QrCheckInUiState.Inactivo,
    val segundosQr: Int = DURACION_QR_DEMO_SEGUNDOS,
    val esModoDemo: Boolean = false,
    val mensajeFuncionPendiente: String? = null,
    val fechaReferencia: LocalDate = LocalDate.now(),
)

internal const val DURACION_QR_DEMO_SEGUNDOS = 102
