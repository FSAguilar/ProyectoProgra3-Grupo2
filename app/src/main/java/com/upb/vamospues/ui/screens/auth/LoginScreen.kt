package com.upb.vamospues.ui.screens.auth

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.upb.vamospues.ui.components.AuroraBackground
import com.upb.vamospues.ui.theme.MyApplicationTheme

/**
 * Inicio de sesión con correo y contraseña. La pantalla solo dibuja el estado y avisa de eventos:
 * no valida ni conoce Firebase. La contraseña llega como estado local efímero de quien la llama.
 */
@Composable
fun LoginScreen(
    state: AuthFormularioUiState,
    contrasena: String,
    onEmailChange: (String) -> Unit,
    onContrasenaChange: (String) -> Unit,
    onEntrar: () -> Unit,
    onCrearCuenta: () -> Unit,
    onOlvideContrasena: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val habilitado = !state.enviando
    AuthScaffold(modifier) {
        EncabezadoAuth(titulo = "Iniciar sesión", subtitulo = "Encuentra planes y personas cerca de ti.")
        CampoCorreo(valor = state.email, onCambio = onEmailChange, habilitado = habilitado)
        CampoContrasena(
            valor = contrasena,
            onCambio = onContrasenaChange,
            habilitado = habilitado,
            imeAction = ImeAction.Done,
            onAccionTeclado = { if (habilitado) onEntrar() },
        )
        state.error?.let { MensajeAuth(it, esError = true) }
        BotonPrincipalAuth(texto = "Entrar", enviando = state.enviando, onClick = onEntrar)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            TextButton(
                onClick = onOlvideContrasena,
                enabled = habilitado,
                modifier = Modifier.heightIn(min = 48.dp),
            ) { Text("Olvidé mi contraseña") }
            TextButton(
                onClick = onCrearCuenta,
                enabled = habilitado,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
            ) {
                Text(
                    "¿No tienes cuenta? Crear una cuenta",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun LoginPreview(state: AuthFormularioUiState, contrasena: String = "") {
    MyApplicationTheme {
        AuroraBackground(Modifier.fillMaxSize()) {
            LoginScreen(
                state = state,
                contrasena = contrasena,
                onEmailChange = {},
                onContrasenaChange = {},
                onEntrar = {},
                onCrearCuenta = {},
                onOlvideContrasena = {},
            )
        }
    }
}

@Preview(name = "Login · Normal", showBackground = true)
@Preview(name = "Login · Normal oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun LoginNormalPreview() = LoginPreview(AuthFormularioUiState())

@Preview(name = "Login · Enviando", showBackground = true)
@Preview(name = "Login · Enviando oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun LoginEnviandoPreview() =
    LoginPreview(AuthFormularioUiState(email = "valeria@example.com", enviando = true), contrasena = "secreta")

@Preview(name = "Login · Error", showBackground = true)
@Preview(name = "Login · Error oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun LoginErrorPreview() = LoginPreview(
    AuthFormularioUiState(email = "valeria@example.com", error = "Correo o contraseña incorrectos."),
    contrasena = "secreta",
)
