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

internal const val MENSAJE_CONTRASENAS_DISTINTAS = "Las contraseñas no coinciden."
internal const val AYUDA_CONTRASENA = "Usa al menos 6 caracteres."

/**
 * Registro de cuenta. Solo pide nombre, correo y contraseña: el rol, el estado y el karma los asigna
 * el servidor (USUARIO, ACTIVA, 0). Ningún campo permite elegir permisos.
 */
@Composable
fun RegistroScreen(
    state: AuthFormularioUiState,
    contrasena: String,
    confirmacion: String,
    onNombreChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onContrasenaChange: (String) -> Unit,
    onConfirmacionChange: (String) -> Unit,
    onCrearCuenta: () -> Unit,
    onYaTengoCuenta: () -> Unit,
    modifier: Modifier = Modifier,
    errorConfirmacion: Boolean = false,
) {
    val habilitado = !state.enviando
    AuthScaffold(modifier) {
        EncabezadoAuth(titulo = "Crear cuenta", subtitulo = "Únete a VamosPues para crear y unirte a planes.")
        CampoNombre(valor = state.nombre, onCambio = onNombreChange, habilitado = habilitado)
        CampoCorreo(valor = state.email, onCambio = onEmailChange, habilitado = habilitado)
        CampoContrasena(
            valor = contrasena,
            onCambio = onContrasenaChange,
            habilitado = habilitado,
            nueva = true,
            textoAyuda = AYUDA_CONTRASENA,
            imeAction = ImeAction.Next,
        )
        CampoContrasena(
            valor = confirmacion,
            onCambio = onConfirmacionChange,
            habilitado = habilitado,
            etiqueta = "Confirmar contraseña",
            nueva = true,
            esError = errorConfirmacion,
            textoAyuda = if (errorConfirmacion) MENSAJE_CONTRASENAS_DISTINTAS else null,
            imeAction = ImeAction.Done,
            onAccionTeclado = { if (habilitado) onCrearCuenta() },
        )
        state.error?.let { MensajeAuth(it, esError = true) }
        BotonPrincipalAuth(texto = "Crear cuenta", enviando = state.enviando, onClick = onCrearCuenta)
        TextButton(
            onClick = onYaTengoCuenta,
            enabled = habilitado,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text("Ya tengo cuenta", style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun RegistroPreview(state: AuthFormularioUiState, errorConfirmacion: Boolean = false) {
    MyApplicationTheme {
        AuroraBackground(Modifier.fillMaxSize()) {
            RegistroScreen(
                state = state,
                contrasena = if (state.email.isEmpty()) "" else "secreta",
                confirmacion = if (state.email.isEmpty()) "" else if (errorConfirmacion) "otra" else "secreta",
                onNombreChange = {},
                onEmailChange = {},
                onContrasenaChange = {},
                onConfirmacionChange = {},
                onCrearCuenta = {},
                onYaTengoCuenta = {},
                errorConfirmacion = errorConfirmacion,
            )
        }
    }
}

@Preview(name = "Registro · Normal", showBackground = true)
@Preview(name = "Registro · Normal oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun RegistroNormalPreview() = RegistroPreview(AuthFormularioUiState())

@Preview(name = "Registro · Enviando", showBackground = true)
@Composable
private fun RegistroEnviandoPreview() = RegistroPreview(
    AuthFormularioUiState(email = "valeria@example.com", nombre = "Valeria Torres", enviando = true),
)

@Preview(name = "Registro · Error", showBackground = true)
@Preview(name = "Registro · Error oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun RegistroErrorPreview() = RegistroPreview(
    AuthFormularioUiState(
        email = "valeria@example.com",
        nombre = "Valeria Torres",
        error = "No se pudo crear la cuenta. Revisa los datos e inténtalo de nuevo.",
    ),
)

@Preview(name = "Registro · Contraseñas distintas", showBackground = true)
@Composable
private fun RegistroConfirmacionPreview() = RegistroPreview(
    AuthFormularioUiState(email = "valeria@example.com", nombre = "Valeria Torres"),
    errorConfirmacion = true,
)
