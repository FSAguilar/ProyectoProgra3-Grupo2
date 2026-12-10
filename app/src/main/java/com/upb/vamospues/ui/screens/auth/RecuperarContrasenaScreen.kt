package com.upb.vamospues.ui.screens.auth

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.upb.vamospues.ui.components.AuroraBackground
import com.upb.vamospues.ui.theme.MyApplicationTheme

/** Mensaje genérico: no revela si el correo pertenece a una cuenta registrada. */
internal const val MENSAJE_RECUPERACION_ENVIADA =
    "Si el correo corresponde a una cuenta, te enviaremos un enlace para restablecer la contraseña. " +
        "Revisa también la carpeta de spam."

@Composable
fun RecuperarContrasenaScreen(
    state: AuthFormularioUiState,
    enviada: Boolean,
    onEmailChange: (String) -> Unit,
    onEnviar: () -> Unit,
    onVolverAlLogin: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val habilitado = !state.enviando
    AuthScaffold(modifier) {
        EncabezadoAuth(
            titulo = "Recuperar contraseña",
            subtitulo = "Escribe tu correo y te enviaremos un enlace para crear una nueva contraseña.",
        )
        CampoCorreo(
            valor = state.email,
            onCambio = onEmailChange,
            habilitado = habilitado,
            imeAction = ImeAction.Send,
            onAccionTeclado = { if (habilitado) onEnviar() },
        )
        when {
            state.error != null -> MensajeAuth(state.error, esError = true)
            enviada -> MensajeAuth(MENSAJE_RECUPERACION_ENVIADA, esError = false)
        }
        BotonPrincipalAuth(
            texto = if (enviada) "Enviar de nuevo" else "Enviar enlace",
            enviando = state.enviando,
            onClick = onEnviar,
        )
        TextButton(
            onClick = onVolverAlLogin,
            enabled = habilitado,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text("Volver a iniciar sesión", style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun RecuperarPreview(state: AuthFormularioUiState, enviada: Boolean = false) {
    MyApplicationTheme {
        AuroraBackground(Modifier.fillMaxSize()) {
            RecuperarContrasenaScreen(
                state = state,
                enviada = enviada,
                onEmailChange = {},
                onEnviar = {},
                onVolverAlLogin = {},
            )
        }
    }
}

@Preview(name = "Recuperar · Normal", showBackground = true)
@Preview(name = "Recuperar · Normal oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun RecuperarNormalPreview() = RecuperarPreview(AuthFormularioUiState())

@Preview(name = "Recuperar · Enviando", showBackground = true)
@Composable
private fun RecuperarEnviandoPreview() =
    RecuperarPreview(AuthFormularioUiState(email = "valeria@example.com", enviando = true))

@Preview(name = "Recuperar · Enviado", showBackground = true)
@Preview(name = "Recuperar · Enviado oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun RecuperarEnviadoPreview() =
    RecuperarPreview(AuthFormularioUiState(email = "valeria@example.com"), enviada = true)

@Preview(name = "Recuperar · Error", showBackground = true)
@Composable
private fun RecuperarErrorPreview() = RecuperarPreview(
    AuthFormularioUiState(email = "valeria", error = "Escribe un correo válido."),
)
