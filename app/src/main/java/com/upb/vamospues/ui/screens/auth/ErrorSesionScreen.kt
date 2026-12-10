package com.upb.vamospues.ui.screens.auth

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.upb.vamospues.ui.components.AuroraBackground
import com.upb.vamospues.ui.theme.FullShape
import com.upb.vamospues.ui.theme.MyApplicationTheme

/**
 * No se pudo validar la sesión o el perfil (red, servidor o 401/403). Nunca deja pasar al grafo
 * protegido: solo permite reintentar o salir.
 */
@Composable
fun ErrorSesionScreen(
    mensaje: String,
    reintentando: Boolean,
    onReintentar: () -> Unit,
    onCerrarSesion: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AuthScaffold(modifier) {
        EncabezadoAuth(titulo = "No pudimos validar tu sesión", subtitulo = "Tus datos no se han perdido.")
        MensajeAuth(mensaje, esError = true)
        BotonPrincipalAuth(texto = "Reintentar", enviando = reintentando, onClick = onReintentar)
        OutlinedButton(
            onClick = onCerrarSesion,
            enabled = !reintentando,
            shape = FullShape,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
        ) { Text("Cerrar sesión", style = MaterialTheme.typography.labelLarge) }
    }
}

@Preview(name = "Error de sesión", showBackground = true)
@Preview(name = "Error de sesión oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun ErrorSesionPreview() {
    MyApplicationTheme {
        AuroraBackground(Modifier.fillMaxSize()) {
            ErrorSesionScreen(
                mensaje = "No hay conexión a internet. Revisa tu red e inténtalo de nuevo.",
                reintentando = false,
                onReintentar = {},
                onCerrarSesion = {},
            )
        }
    }
}

@Preview(name = "Error de sesión · Reintentando", showBackground = true)
@Composable
private fun ErrorSesionReintentandoPreview() {
    MyApplicationTheme {
        AuroraBackground(Modifier.fillMaxSize()) {
            ErrorSesionScreen(
                mensaje = "No pudimos cargar tu perfil.",
                reintentando = true,
                onReintentar = {},
                onCerrarSesion = {},
            )
        }
    }
}
