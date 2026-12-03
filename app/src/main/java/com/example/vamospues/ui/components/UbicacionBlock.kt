package com.example.vamospues.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.vamospues.ui.theme.MyApplicationTheme

@Composable
fun UbicacionBlock(
    nombreLugar: String,
    direccion: String,
    referencia: String,
    onComoLlegarClick: () -> Unit,
    modifier: Modifier = Modifier,
    mapa: (@Composable () -> Unit)? = null,
) {
    val colores = MaterialTheme.colorScheme

    Surface(
        shape = MaterialTheme.shapes.large,
        color = colores.surface,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    tint = colores.primary,
                )
                Text(text = nombreLugar, style = MaterialTheme.typography.titleMedium)
            }
            Text(text = direccion, style = MaterialTheme.typography.bodyMedium)
            if (referencia.isNotBlank()) {
                Text(text = referencia, style = MaterialTheme.typography.bodyMedium)
            }
            mapa?.invoke()
            OutlinedButton(
                onClick = onComoLlegarClick,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, colores.outline),
                contentPadding = PaddingValues(12.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = colores.primary),
            ) {
                Icon(
                    imageVector = Icons.Outlined.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Text(
                    text = "Cómo llegar",
                    modifier = Modifier.weight(1f).padding(start = 8.dp),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Preview(name = "Claro", widthDp = 328, showBackground = true)
@Preview(name = "Oscuro", widthDp = 328, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun UbicacionBlockPreview() {
    MyApplicationTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            UbicacionBlock(
                nombreLugar = "Cancha Los Pinos",
                direccion = "Av. Los Pinos 240, Lima",
                referencia = "Puerta 2, junto al kiosco",
                onComoLlegarClick = {},
            )
        }
    }
}
