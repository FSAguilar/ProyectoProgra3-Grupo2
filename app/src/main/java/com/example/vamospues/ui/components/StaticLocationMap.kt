package com.example.vamospues.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val PuntoDeEncuentro = "Punto de encuentro"
private const val TextoMarcador = "Punto del encuentro"
private const val DescripcionMapa = "Mapa del punto de encuentro"

@Composable
fun StaticLocationMap(imagen: ByteArray?, modifier: Modifier = Modifier) {
    val mapa by produceState<ImageBitmap?>(null, imagen) {
        value = null
        if (imagen != null) {
            value = withContext(Dispatchers.Default) {
                BitmapFactory.decodeByteArray(imagen, 0, imagen.size)?.asImageBitmap()
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth().height(140.dp),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        val imagenMapa = mapa
        if (imagenMapa != null && imagen != null) {
            Image(
                bitmap = imagenMapa,
                contentDescription = DescripcionMapa,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Fit,
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.LocationOn,
                    contentDescription = PuntoDeEncuentro,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                )
                Text(
                    text = TextoMarcador,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp),
                )
            }
        }
    }
}
