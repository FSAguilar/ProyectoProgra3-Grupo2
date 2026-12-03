package com.example.vamospues.ui.screens.crearlobby

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.vamospues.Config
import com.example.vamospues.data.FakeData
import com.example.vamospues.ui.components.AuroraBackground
import com.example.vamospues.ui.components.DemoEstadoSelector
import com.example.vamospues.ui.components.ExpressiveHeader
import com.example.vamospues.ui.theme.FullShape
import com.example.vamospues.ui.theme.MyApplicationTheme
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class CrearLobbyVariant(val etiqueta: String) {
    DATOS("Datos"),
    PRIVADO("Ubicación privada"),
    VALIDACION("Validación"),
    PUBLICANDO("Publicando"),
    FECHA("Fecha"),
    HORA("Hora"),
    CATEGORIA("Categoría"),
    VACIO("Formulario vacío"),
}

private const val TituloDemo = "Fútbol al caer la tarde"
private const val DescripcionDemo = "Una pichanga tranquila. Trae agua y ganas de jugar."
private const val PublicarLobby = "Publicar lobby"
private const val Cancelar = "Cancelar"

private val formatoFecha = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es"))
private val formatoHora = DateTimeFormatter.ofPattern("HH:mm")
private val horaPorDefecto = LocalTime.of(19, 0)

private fun LocalDate.aMillisUtc(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.aFechaUtc(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
private fun CampoFormulario(
    valor: String,
    onValueChange: (String) -> Unit,
    etiqueta: String,
    modifier: Modifier = Modifier,
    multilinea: Boolean = false,
    error: String? = null,
) {
    val colores = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        BasicTextField(
            value = valor,
            onValueChange = onValueChange,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = etiqueta },
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colores.onSurface),
            singleLine = !multilinea,
            cursorBrush = SolidColor(colores.primary),
            decorationBox = { editor ->
                ContenedorCampo(
                    etiqueta = etiqueta,
                    error = error,
                    modifier = Modifier.heightIn(min = if (multilinea && valor.isNotBlank()) 94.dp else 72.dp),
                    contenido = { editor() },
                )
            },
        )
        if (error != null) {
            Text(error, color = colores.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun ContenedorCampo(
    etiqueta: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    contenido: @Composable () -> Unit,
) {
    val colores = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = colores.surface,
        border = BorderStroke(1.dp, if (error == null) colores.outline else colores.error),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                etiqueta,
                style = MaterialTheme.typography.labelMedium,
                color = if (error == null) colores.onSurfaceVariant else colores.error,
            )
            contenido()
        }
    }
}

@Composable
private fun CampoSelector(
    valor: String,
    etiqueta: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val campo: @Composable () -> Unit = {
        ContenedorCampo(etiqueta, modifier = Modifier.heightIn(min = 72.dp), error = error) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(valor, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onClick == null) {
            campo()
        } else {
            Surface(onClick = onClick, shape = MaterialTheme.shapes.medium, color = Color.Transparent) {
                campo()
            }
        }
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun CrearLobbyScreen(
    onBackClick: () -> Unit,
    onPublishSuccess: () -> Unit,
    modifier: Modifier = Modifier,
) = FormularioCrearLobby(onBackClick, onPublishSuccess, modifier)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormularioCrearLobby(
    onBackClick: () -> Unit,
    onPublishSuccess: () -> Unit,
    modifier: Modifier = Modifier,
    varianteInicial: CrearLobbyVariant = CrearLobbyVariant.DATOS,
    enPreview: Boolean = false,
) {
    val vacioInicial = varianteInicial == CrearLobbyVariant.VACIO
    val hoy = if (enPreview) LocalDate.of(2026, 11, 18) else LocalDate.now()
    val fechaInicial = hoy.plusDays(1).toEpochDay()
    val horaInicial = horaPorDefecto.toSecondOfDay() / 60
    val primeraCategoria = FakeData.categorias.firstOrNull()?.nombre ?: "Fútbol"
    var titulo by rememberSaveable {
        mutableStateOf(if (vacioInicial || varianteInicial == CrearLobbyVariant.VALIDACION) "" else TituloDemo)
    }
    var descripcion by rememberSaveable { mutableStateOf(if (vacioInicial) "" else DescripcionDemo) }
    var categoriaSeleccionada by rememberSaveable { mutableStateOf(if (vacioInicial) "" else primeraCategoria) }
    var categoriaExpanded by rememberSaveable { mutableStateOf(varianteInicial == CrearLobbyVariant.CATEGORIA) }
    // Guardados como epochDay / minuto del día para sobrevivir a rotaciones; null = sin elegir.
    var fechaDia by rememberSaveable { mutableStateOf<Long?>(fechaInicial.takeUnless { vacioInicial }) }
    var horaMinuto by rememberSaveable { mutableStateOf<Int?>(horaInicial.takeUnless { vacioInicial }) }
    var mostrarFecha by rememberSaveable { mutableStateOf(varianteInicial == CrearLobbyVariant.FECHA) }
    var mostrarHora by rememberSaveable { mutableStateOf(varianteInicial == CrearLobbyVariant.HORA) }
    var intentoPublicar by rememberSaveable { mutableStateOf(false) }
    val fecha = fechaDia?.let(LocalDate::ofEpochDay)
    val hora = horaMinuto?.let { LocalTime.of(it / 60, it % 60) }
    var cupos by remember { mutableStateOf(10) }
    var esPrivado by rememberSaveable { mutableStateOf(varianteInicial == CrearLobbyVariant.PRIVADO) }
    var requiereAprobacion by remember { mutableStateOf(true) }
    var nombreLugar by remember { mutableStateOf("Cancha Los Pinos") }
    var direccion by remember { mutableStateOf("Av. Los Pinos 240, Lima") }
    var referencia by remember { mutableStateOf("Puerta 2, junto al kiosco") }

    var varianteDemo by rememberSaveable { mutableStateOf(varianteInicial) }
    var isPublishing by remember { mutableStateOf(false) }

    val mostrarErrores = varianteDemo == CrearLobbyVariant.VALIDACION || intentoPublicar
    val tituloError = if (mostrarErrores && titulo.isBlank()) "El título es obligatorio." else null
    val fechaHoraFutura = fecha != null && hora != null && LocalDateTime.of(fecha, hora).isAfter(LocalDateTime.now())
    val errorFecha = if (mostrarErrores && fecha == null) "Selecciona una fecha" else null
    val errorHora = when {
        !mostrarErrores -> null
        hora == null -> "Selecciona una hora"
        fecha != null && !fechaHoraFutura -> "La fecha y hora deben ser futuras"
        else -> null
    }

    val publicando = isPublishing || varianteDemo == CrearLobbyVariant.PUBLICANDO
    val formularioVacio = titulo.isBlank() && descripcion.isBlank() &&
        categoriaSeleccionada.isBlank() && fecha == null && hora == null
    val mostrandoSelector = mostrarFecha
    val cerrarSelector = {
        mostrarFecha = false
        if (varianteDemo == CrearLobbyVariant.FECHA) {
            varianteDemo = CrearLobbyVariant.DATOS
        }
    }

    BackHandler(enabled = mostrandoSelector, onBack = cerrarSelector)
    Scaffold(
        topBar = {
            ExpressiveHeader(
                titulo = "Crear lobby",
                onVolver = if (mostrandoSelector) cerrarSelector else onBackClick,
            )
        },
        bottomBar = {
            if (!mostrandoSelector) {
                Button(
                    onClick = {
                        intentoPublicar = true
                        if (titulo.isNotBlank() && fechaHoraFutura) {
                            isPublishing = true
                            onPublishSuccess()
                        }
                    },
                    enabled = !publicando && !formularioVacio,
                    colors = ButtonDefaults.buttonColors(
                        disabledContainerColor = if (publicando) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                        disabledContentColor = if (publicando) MaterialTheme.colorScheme.onPrimary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(16.dp).heightIn(min = 48.dp),
                    shape = FullShape,
                ) {
                    Text(if (publicando) "Publicando..." else PublicarLobby)
                }
            }
        },
        modifier = modifier,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding).consumeWindowInsets(innerPadding),
        ) {
            if (Config.MODO_DEMO && !enPreview && !mostrandoSelector) {
                DemoEstadoSelector(
                    estados = CrearLobbyVariant.entries.map { it.etiqueta },
                    estadoActual = if (esPrivado && varianteDemo == CrearLobbyVariant.DATOS) {
                        CrearLobbyVariant.PRIVADO.etiqueta
                    } else {
                        varianteDemo.etiqueta
                    },
                    onEstadoSelected = { etiqueta ->
                        val siguiente = CrearLobbyVariant.entries.first { it.etiqueta == etiqueta }
                        varianteDemo = siguiente
                        intentoPublicar = false
                        when (siguiente) {
                            CrearLobbyVariant.FECHA -> mostrarFecha = true
                            CrearLobbyVariant.HORA -> mostrarHora = true
                            CrearLobbyVariant.CATEGORIA -> categoriaExpanded = true
                            else -> {
                                titulo = if (siguiente == CrearLobbyVariant.VACIO ||
                                    siguiente == CrearLobbyVariant.VALIDACION) "" else TituloDemo
                                descripcion = if (siguiente == CrearLobbyVariant.VACIO) "" else DescripcionDemo
                                categoriaSeleccionada = if (siguiente == CrearLobbyVariant.VACIO) "" else primeraCategoria
                                fechaDia = fechaInicial.takeUnless { siguiente == CrearLobbyVariant.VACIO }
                                horaMinuto = horaInicial.takeUnless { siguiente == CrearLobbyVariant.VACIO }
                                esPrivado = siguiente == CrearLobbyVariant.PRIVADO
                            }
                        }
                    },
                )
            }

            if (mostrarFecha) {
                SelectorFecha(fecha, hoy, cerrarSelector) { fechaDia = it.toEpochDay() }
                return@Column
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("CREAR LOBBY", style = MaterialTheme.typography.labelSmall)
                    Text("Todo empieza\ncon un plan", style = MaterialTheme.typography.headlineLarge)
                }
                Text("Datos del plan", style = MaterialTheme.typography.titleMedium)

                CampoFormulario(titulo, { titulo = it }, "Título", error = tituloError)
                CampoFormulario(descripcion, { descripcion = it }, "Descripción", multilinea = true)

                ExposedDropdownMenuBox(
                    expanded = categoriaExpanded,
                    onExpandedChange = { categoriaExpanded = it },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    CampoSelector(
                        valor = categoriaSeleccionada,
                        etiqueta = "Categoría",
                        modifier = Modifier.fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    )
                    ExposedDropdownMenu(
                        expanded = categoriaExpanded,
                        onDismissRequest = { categoriaExpanded = false },
                        shape = MaterialTheme.shapes.medium,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        FakeData.categorias.forEach { cat ->
                            val seleccionada = cat.nombre == categoriaSeleccionada
                            val colores = MaterialTheme.colorScheme
                            DropdownMenuItem(
                                text = { Text(cat.nombre, color = if (seleccionada) colores.onPrimaryContainer else colores.onSurface) },
                                trailingIcon = if (seleccionada) {
                                    { Icon(Icons.Rounded.Check, contentDescription = "Seleccionada", tint = colores.primary) }
                                } else null,
                                modifier = if (seleccionada) Modifier.background(colores.primaryContainer) else Modifier,
                                onClick = {
                                    categoriaSeleccionada = cat.nombre
                                    categoriaExpanded = false
                                },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CampoSelector(
                        valor = fecha?.format(formatoFecha).orEmpty(),
                        etiqueta = "Fecha",
                        error = errorFecha,
                        onClick = { mostrarFecha = true },
                        modifier = Modifier.weight(1f)
                    )
                    CampoSelector(
                        valor = hora?.format(formatoHora).orEmpty(),
                        etiqueta = "Hora",
                        error = errorHora,
                        onClick = { mostrarHora = true },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Cupo máximo
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Cupo máximo",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = { if (cupos > 1) cupos-- },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Text(text = "−", style = MaterialTheme.typography.labelLarge)
                            }
                            Text(
                                text = cupos.toString(),
                                style = MaterialTheme.typography.titleMedium
                            )
                            IconButton(
                                onClick = { cupos++ },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Text(text = "+", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                Text(
                    text = "Acceso y ubicación",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )

                // Visibility Segmented / Filter chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !esPrivado,
                        onClick = { esPrivado = false },
                        label = { Text(text = "Público") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                    FilterChip(
                        selected = esPrivado,
                        onClick = { esPrivado = true },
                        label = { Text(text = "Privado") },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        shape = MaterialTheme.shapes.medium,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                    )
                }

                if (esPrivado) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Código: VP-7K2M",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Requiere aprobación",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Switch(
                        checked = requiereAprobacion,
                        onCheckedChange = { requiereAprobacion = it }
                    )
                }

                // Ubicación block / Map preview placeholder
                Text(
                    text = "Ubicación",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = "Punto de encuentro",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Punto del encuentro",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(8.dp)
                        )
                    }
                }

                CampoFormulario(nombreLugar, { nombreLugar = it }, "Nombre del lugar")

                CampoFormulario(direccion, { direccion = it }, "Dirección")

                CampoFormulario(referencia, { referencia = it }, "Referencia")

                Text(
                    text = if (esPrivado) "Solo entran con invitación. Se revisará antes de publicar."
                        else "Se revisará antes de publicarse.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (mostrarHora) {
        SelectorHora(
            hora = hora ?: horaPorDefecto,
            onCancelar = {
                mostrarHora = false
                if (varianteDemo == CrearLobbyVariant.HORA) {
                    varianteDemo = CrearLobbyVariant.DATOS
                }
            },
            onConfirmar = { horaMinuto = it },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorFecha(
    fecha: LocalDate?,
    hoy: LocalDate,
    onCancelar: () -> Unit,
    onConfirmar: (LocalDate) -> Unit,
) {
    val hoyUtc = hoy.aMillisUtc()
    val picker = rememberDatePickerState(
        initialSelectedDateMillis = fecha?.aMillisUtc(),
        initialDisplayedMonthMillis = (fecha ?: hoy).aMillisUtc(),
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis >= hoyUtc
            override fun isSelectableYear(year: Int): Boolean = year >= hoy.year
        },
    )
    val fechaElegida = picker.selectedDateMillis?.aFechaUtc()?.takeUnless { it.isBefore(hoy) }
    ContenidoSelector(
        titulo = "Fecha del encuentro",
        confirmacion = "Confirmar fecha",
        confirmarHabilitado = fechaElegida != null,
        onConfirmar = {
            fechaElegida?.let {
                onConfirmar(it)
                onCancelar()
            }
        },
        onCancelar = onCancelar,
    ) {
        val colores = MaterialTheme.colorScheme
        Surface(shape = MaterialTheme.shapes.large, color = colores.surface) {
            Column {
                Column(
                    modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Seleccionar fecha",
                        style = MaterialTheme.typography.labelMedium,
                        color = colores.onSurfaceVariant,
                    )
                    if (fechaElegida != null) {
                        Text(
                            fechaElegida.format(formatoFechaCorta).replaceFirstChar { it.uppercase() },
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    }
                }
                DatePicker(
                    state = picker,
                    modifier = Modifier.fillMaxWidth(),
                    colors = DatePickerDefaults.colors(containerColor = colores.surface),
                    showModeToggle = false,
                    title = null,
                    headline = null,
                )
            }
        }
    }
}

private val formatoFechaCorta = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.forLanguageTag("es"))

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SelectorHora(
    hora: LocalTime,
    onCancelar: () -> Unit,
    onConfirmar: (Int) -> Unit,
) {
    val pickerState = rememberTimePickerState(
        initialHour = hora.hour,
        initialMinute = hora.minute,
        is24Hour = true,
    )

    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text("Hora del encuentro") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                TimePicker(state = pickerState)
                Text(
                    text = "Formato de 24 horas",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirmar(pickerState.hour * 60 + pickerState.minute)
                    onCancelar()
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text("Confirmar hora")
            }
        },
        dismissButton = {
            TextButton(onClick = onCancelar, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(Cancelar)
            }
        },
    )
}

@Composable
private fun ContenidoSelector(
    titulo: String,
    confirmacion: String,
    confirmarHabilitado: Boolean,
    onConfirmar: () -> Unit,
    onCancelar: () -> Unit,
    contenido: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(titulo, style = MaterialTheme.typography.titleMedium)
        contenido()
        Button(
            onClick = onConfirmar,
            enabled = confirmarHabilitado,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = FullShape,
        ) {
            Text(confirmacion)
        }
        OutlinedButton(
            onClick = onCancelar,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            shape = FullShape,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.primary,
            ),
        ) {
            Text(Cancelar)
        }
    }
}

@Composable
private fun VistaPreviaCrearLobby(variante: CrearLobbyVariant) {
    MyApplicationTheme {
        AuroraBackground(Modifier.fillMaxSize()) {
            FormularioCrearLobby(
                onBackClick = {},
                onPublishSuccess = {},
                varianteInicial = variante,
                enPreview = true,
            )
        }
    }
}

@Preview(name = "Datos · Claro", widthDp = 360, heightDp = 752, locale = "es-rES")
@Preview(name = "Datos · Oscuro", widthDp = 360, heightDp = 752, locale = "es-rES", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CrearLobbyScreenPreview() = VistaPreviaCrearLobby(CrearLobbyVariant.DATOS)

@Preview(name = "Ubicación privada · Claro", widthDp = 360, heightDp = 752, locale = "es-rES")
@Preview(name = "Ubicación privada · Oscuro", widthDp = 360, heightDp = 752, locale = "es-rES", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CrearLobbyPrivadoPreview() = VistaPreviaCrearLobby(CrearLobbyVariant.PRIVADO)

@Preview(name = "Validación · Claro", widthDp = 360, heightDp = 752, locale = "es-rES")
@Preview(name = "Validación · Oscuro", widthDp = 360, heightDp = 752, locale = "es-rES", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CrearLobbyValidacionPreview() = VistaPreviaCrearLobby(CrearLobbyVariant.VALIDACION)

@Preview(name = "Publicando · Claro", widthDp = 360, heightDp = 752, locale = "es-rES")
@Preview(name = "Publicando · Oscuro", widthDp = 360, heightDp = 752, locale = "es-rES", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CrearLobbyPublicandoPreview() = VistaPreviaCrearLobby(CrearLobbyVariant.PUBLICANDO)

@Preview(name = "Fecha · Claro", widthDp = 360, heightDp = 752, locale = "es-rES")
@Preview(name = "Fecha · Oscuro", widthDp = 360, heightDp = 752, locale = "es-rES", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CrearLobbyFechaPreview() = VistaPreviaCrearLobby(CrearLobbyVariant.FECHA)

@Preview(name = "Hora · Claro", widthDp = 360, heightDp = 752, locale = "es-rES")
@Preview(name = "Hora · Oscuro", widthDp = 360, heightDp = 752, locale = "es-rES", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CrearLobbyHoraPreview() = VistaPreviaCrearLobby(CrearLobbyVariant.HORA)

@Preview(name = "Categoría · Claro", widthDp = 360, heightDp = 752, locale = "es-rES")
@Preview(name = "Categoría · Oscuro", widthDp = 360, heightDp = 752, locale = "es-rES", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CrearLobbyCategoriaPreview() = VistaPreviaCrearLobby(CrearLobbyVariant.CATEGORIA)

@Preview(name = "Formulario vacío · Claro", widthDp = 360, heightDp = 752, locale = "es-rES")
@Preview(name = "Formulario vacío · Oscuro", widthDp = 360, heightDp = 752, locale = "es-rES", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CrearLobbyVacioPreview() = VistaPreviaCrearLobby(CrearLobbyVariant.VACIO)
