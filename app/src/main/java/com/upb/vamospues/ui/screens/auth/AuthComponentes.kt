package com.upb.vamospues.ui.screens.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.upb.vamospues.R
import com.upb.vamospues.ui.theme.FullShape

private val AnchoMaximoFormulario = 480.dp
private val TamanoIsotipo = 72.dp
private val TamanoProgresoBoton = 24.dp

/** Variantes comunes de un formulario del flujo de acceso. */
enum class FormularioAuthVariante { NORMAL, ENVIANDO, ERROR }

internal fun AuthFormularioUiState.variante(): FormularioAuthVariante = when {
    enviando -> FormularioAuthVariante.ENVIANDO
    error != null -> FormularioAuthVariante.ERROR
    else -> FormularioAuthVariante.NORMAL
}

/** Contenedor de las pantallas de acceso: fondo transparente sobre AuroraBackground, centrado y desplazable. */
@Composable
internal fun AuthScaffold(
    modifier: Modifier = Modifier,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(containerColor = Color.Transparent, modifier = modifier) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = AnchoMaximoFormulario)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                content = contenido,
            )
        }
    }
}

@Composable
internal fun EncabezadoAuth(titulo: String, subtitulo: String) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(bottom = 8.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_isotipo_color),
            contentDescription = "Logo de VamosPues",
            modifier = Modifier.size(TamanoIsotipo),
        )
        Text(
            text = titulo,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = subtitulo,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
internal fun CampoCorreo(
    valor: String,
    onCambio: (String) -> Unit,
    habilitado: Boolean,
    imeAction: ImeAction = ImeAction.Next,
    onAccionTeclado: () -> Unit = {},
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text("Correo electrónico") },
        singleLine = true,
        enabled = habilitado,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Email,
            imeAction = imeAction,
            autoCorrectEnabled = false,
        ),
        keyboardActions = KeyboardActions(onAny = { onAccionTeclado() }),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentType = ContentType.EmailAddress + ContentType.Username },
    )
}

@Composable
internal fun CampoNombre(
    valor: String,
    onCambio: (String) -> Unit,
    habilitado: Boolean,
    imeAction: ImeAction = ImeAction.Next,
    onAccionTeclado: () -> Unit = {},
) {
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text("Nombre") },
        supportingText = { Text("Así te verán los demás en los lobbies.") },
        singleLine = true,
        enabled = habilitado,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(onAny = { onAccionTeclado() }),
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentType = ContentType.PersonFullName },
    )
}

/**
 * Campo de contraseña. El valor vive solo en el estado local efímero de la pantalla: nunca en el
 * ViewModel, en estado guardado (Bundle), en preferencias ni en registros.
 */
@Composable
internal fun CampoContrasena(
    valor: String,
    onCambio: (String) -> Unit,
    habilitado: Boolean,
    etiqueta: String = "Contraseña",
    nueva: Boolean = false,
    textoAyuda: String? = null,
    esError: Boolean = false,
    imeAction: ImeAction = ImeAction.Done,
    onAccionTeclado: () -> Unit = {},
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = valor,
        onValueChange = onCambio,
        label = { Text(etiqueta) },
        singleLine = true,
        enabled = habilitado,
        isError = esError,
        supportingText = textoAyuda?.let { { Text(it) } },
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction,
            autoCorrectEnabled = false,
        ),
        keyboardActions = KeyboardActions(onAny = { onAccionTeclado() }),
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = if (visible) "Ocultar contraseña" else "Mostrar contraseña",
                )
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .semantics { contentType = if (nueva) ContentType.NewPassword else ContentType.Password },
    )
}

/** Mensaje de error o informativo anunciado por lectores de pantalla. */
@Composable
internal fun MensajeAuth(texto: String, esError: Boolean) {
    Text(
        text = texto,
        style = MaterialTheme.typography.bodyMedium,
        color = if (esError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** Botón principal: se desactiva mientras se envía para impedir el doble envío. */
@Composable
internal fun BotonPrincipalAuth(texto: String, enviando: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = !enviando,
        shape = FullShape,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) {
        if (enviando) {
            CircularProgressIndicator(
                modifier = Modifier
                    .size(TamanoProgresoBoton)
                    .semantics { contentDescription = "Enviando" },
                strokeWidth = 2.dp,
            )
        } else {
            Text(texto, style = MaterialTheme.typography.labelLarge)
        }
    }
}
