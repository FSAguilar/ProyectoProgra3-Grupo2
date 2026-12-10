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

/**
 * La cuenta existe en Firebase pero falta el perfil de VamosPues (registro nuevo o interrumpido).
 * Solo se pide el nombre: el correo sale de la identidad verificada y no se puede editar.
 */
@Composable
fun CompletarPerfilScreen(
    state: AuthFormularioUiState,
    email: String,
    onNombreChange: (String) -> Unit,
    onContinuar: () -> Unit,
    onCerrarSesion: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val habilitado = !state.enviando
    AuthScaffold(modifier) {
        EncabezadoAuth(
            titulo = "Completa tu perfil",
            subtitulo = "Tu cuenta $email está lista. Falta tu nombre para empezar a usar VamosPues.",
        )
        CampoNombre(
            valor = state.nombre,
            onCambio = onNombreChange,
            habilitado = habilitado,
            imeAction = ImeAction.Done,
            onAccionTeclado = { if (habilitado) onContinuar() },
        )
        state.error?.let { MensajeAuth(it, esError = true) }
        BotonPrincipalAuth(texto = "Continuar", enviando = state.enviando, onClick = onContinuar)
        TextButton(
            onClick = onCerrarSesion,
            enabled = habilitado,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text("Cerrar sesión", style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun CompletarPerfilPreview(state: AuthFormularioUiState) {
    MyApplicationTheme {
        AuroraBackground(Modifier.fillMaxSize()) {
            CompletarPerfilScreen(
                state = state,
                email = "valeria@example.com",
                onNombreChange = {},
                onContinuar = {},
                onCerrarSesion = {},
            )
        }
    }
}

@Preview(name = "Completar perfil · Normal", showBackground = true)
@Preview(name = "Completar perfil · Normal oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun CompletarPerfilNormalPreview() = CompletarPerfilPreview(AuthFormularioUiState(nombre = "Valeria Torres"))

@Preview(name = "Completar perfil · Enviando", showBackground = true)
@Composable
private fun CompletarPerfilEnviandoPreview() =
    CompletarPerfilPreview(AuthFormularioUiState(nombre = "Valeria Torres", enviando = true))

@Preview(name = "Completar perfil · Error", showBackground = true)
@Composable
private fun CompletarPerfilErrorPreview() = CompletarPerfilPreview(
    AuthFormularioUiState(nombre = "", error = "Escribe tu nombre."),
)
