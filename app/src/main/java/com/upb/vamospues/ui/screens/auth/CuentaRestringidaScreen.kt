package com.upb.vamospues.ui.screens.auth

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.upb.vamospues.model.enums.EstadoCuenta
import com.upb.vamospues.ui.components.AuroraBackground
import com.upb.vamospues.ui.screens.perfil.EstadoDeCuenta
import com.upb.vamospues.ui.theme.MyApplicationTheme

/**
 * Cuenta suspendida o baneada: solo muestra el aviso y permite cerrar sesión. No monta el grafo
 * protegido, así que no hay ninguna operación de negocio disponible.
 */
@Composable
fun CuentaRestringidaScreen(
    estado: EstadoCuenta,
    onCerrarSesion: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AuthScaffold(modifier) {
        EncabezadoAuth(
            titulo = "Acceso restringido",
            subtitulo = "Mientras tu cuenta esté restringida no puedes usar las funciones de VamosPues.",
        )
        EstadoDeCuenta(estado)
        Text(
            text = "Si crees que es un error, contacta al equipo de VamosPues.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        BotonPrincipalAuth(texto = "Cerrar sesión", enviando = false, onClick = onCerrarSesion)
    }
}

@Preview(name = "Restringida · Suspendida", showBackground = true)
@Preview(name = "Restringida · Suspendida oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun SuspendidaPreview() {
    MyApplicationTheme {
        AuroraBackground(Modifier.fillMaxSize()) {
            CuentaRestringidaScreen(EstadoCuenta.SUSPENDIDA, onCerrarSesion = {})
        }
    }
}

@Preview(name = "Restringida · Baneada", showBackground = true)
@Preview(name = "Restringida · Baneada oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun BaneadaPreview() {
    MyApplicationTheme {
        AuroraBackground(Modifier.fillMaxSize()) {
            CuentaRestringidaScreen(EstadoCuenta.BANEADA, onCerrarSesion = {})
        }
    }
}
