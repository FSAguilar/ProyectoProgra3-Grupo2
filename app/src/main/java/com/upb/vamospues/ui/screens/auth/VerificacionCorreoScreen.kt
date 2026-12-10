package com.upb.vamospues.ui.screens.auth

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.upb.vamospues.ui.theme.MyApplicationTheme

@Composable
fun VerificacionCorreoScreen(
    email: String,
    state: AuthFormularioUiState,
    onComprobar: () -> Unit,
    onReenviar: () -> Unit,
    onCerrarSesion: () -> Unit,
) {
    AuthScaffold {
        EncabezadoAuth(
            titulo = "Verifica tu correo",
            subtitulo = "Abre el enlace de verificación enviado a $email. Revisa también el correo no deseado.",
        )
        state.error?.let { MensajeAuth(it, esError = true) }
        state.aviso?.let { MensajeAuth(it, esError = false) }
        BotonPrincipalAuth("Ya verifiqué mi correo", state.enviando, onComprobar)
        TextButton(onClick = onReenviar, enabled = !state.enviando) { Text("Reenviar correo") }
        TextButton(onClick = onCerrarSesion) { Text("Cerrar sesión") }
    }
}

@Preview
@Composable
private fun VerificacionPendientePreview() {
    MyApplicationTheme {
        VerificacionCorreoScreen("persona@example.test", AuthFormularioUiState(), {}, {}, {})
    }
}
