package com.example.vamospues.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.vamospues.ui.theme.FullShape
import com.example.vamospues.ui.theme.MyApplicationTheme

@Composable
fun CupoIndicator(
    text: String,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val colores = MaterialTheme.colorScheme
    val fraccion = if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)
    val etiqueta = when {
        text.startsWith("Quedan 0 lugares · ") && fraccion == 1f ->
            text.replaceFirst("Quedan 0 lugares", "Completo")
        text.startsWith("Quedan 1 lugares · ") ->
            text.replaceFirst("Quedan 1 lugares", "Queda 1 lugar")
        else -> text
    }

    Column(
        modifier = modifier.clearAndSetSemantics {
            stateDescription = etiqueta
            progressBarRangeInfo = ProgressBarRangeInfo(fraccion, 0f..1f)
        },
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(text = etiqueta, style = MaterialTheme.typography.labelMedium, color = colores.tertiary)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .background(colores.tertiaryContainer, FullShape),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraccion)
                    .height(4.dp)
                    .background(colores.tertiary, FullShape),
            )
        }
    }
}

@Preview(name = "Claro", widthDp = 328, showBackground = true)
@Preview(name = "Oscuro", widthDp = 328, showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CupoIndicatorPreview() {
    MyApplicationTheme {
        Surface {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                CupoIndicator(text = "Quedan 2 lugares · 8/10", progress = 0.8f)
                CupoIndicator(text = "Quedan 4 lugares · 6/10", progress = 0.6f)
                CupoIndicator(text = "Completo · 10/10", progress = 1f)
                CupoIndicator(text = "Queda 1 lugar · 9/10", progress = 0.9f)
            }
        }
    }
}
