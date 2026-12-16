package com.upb.vamospues.ui.screens.detalle

import android.content.res.Configuration
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.upb.vamospues.data.VamosPuesDependencias
import com.upb.vamospues.data.remote.vamospues.moderacion.GestionContenidoRepository
import com.upb.vamospues.data.remote.vamospues.moderacion.PerfilSolicitante
import com.upb.vamospues.model.ParticipanteVisible
import com.upb.vamospues.model.enums.EstadoParticipacion
import com.upb.vamospues.ui.components.EstadoVacioCard
import com.upb.vamospues.ui.theme.MyApplicationTheme
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class PerfilSolicitanteViewModel(private val repository: GestionContenidoRepository) : ViewModel() {
    private val perfil = MutableStateFlow<Resultado<PerfilSolicitante>?>(null)
    val state = perfil.asStateFlow()
    private var consulta: Job? = null

    fun cargar(lobby: String, usuario: String) {
        consulta?.cancel()
        perfil.value = null
        consulta = viewModelScope.launch { perfil.value = repository.perfil(lobby, usuario) }
    }

    fun cerrar() {
        consulta?.cancel()
        perfil.value = null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GestionParticipantesSheet(
    lobbyId: String,
    participantes: List<ParticipanteVisible>?,
    puedeAceptar: Boolean,
    puedeRechazar: Boolean,
    procesando: Boolean,
    aviso: String?,
    onReintentar: () -> Unit,
    onResolver: (String, Boolean) -> Unit,
    onCerrar: () -> Unit,
) {
    val contexto = LocalContext.current
    val vm: PerfilSolicitanteViewModel = viewModel(factory = viewModelFactory {
        initializer { PerfilSolicitanteViewModel(VamosPuesDependencias.obtener(contexto).gestionContenido) }
    })
    val perfil by vm.state.collectAsStateWithLifecycle()
    var seleccionado by rememberSaveable(lobbyId) { mutableStateOf<String?>(null) }
    LaunchedEffect(lobbyId, seleccionado) {
        val usuario = seleccionado
        if (usuario != null) vm.cargar(lobbyId, usuario) else vm.cerrar()
    }
    ModalBottomSheet(onDismissRequest = onCerrar, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        if (seleccionado == null) {
            GestionParticipantesContenido(participantes, puedeAceptar, puedeRechazar, procesando, aviso,
                onReintentar, { seleccionado = it }, onResolver)
        } else {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                TextButton(onClick = { seleccionado = null }) { Text("Volver a participantes") }
                PerfilSolicitanteContenido(perfil) { seleccionado?.let { vm.cargar(lobbyId, it) } }
            }
        }
    }
}

@Composable
private fun GestionParticipantesContenido(
    participantes: List<ParticipanteVisible>?, puedeAceptar: Boolean, puedeRechazar: Boolean,
    procesando: Boolean, aviso: String?, reintentar: () -> Unit,
    perfil: (String) -> Unit, resolver: (String, Boolean) -> Unit,
) {
    var filtro by rememberSaveable { mutableStateOf(EstadoParticipacion.PENDIENTE) }
    val opciones = mapOf(
        EstadoParticipacion.PENDIENTE to "Pendientes", EstadoParticipacion.CONFIRMADA to "Confirmados",
        EstadoParticipacion.RECHAZADA to "Rechazados", EstadoParticipacion.CANCELADA to "Cancelados",
    )
    val filas = participantes.orEmpty().filter { it.estado == filtro }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Text("Gestionar participantes", style = MaterialTheme.typography.headlineSmall)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                opciones.forEach { (estado, etiqueta) ->
                    FilterChip(selected = filtro == estado, onClick = { filtro = estado }, label = { Text(etiqueta) })
                }
            }
            if (procesando) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (aviso != null) Text(aviso, style = MaterialTheme.typography.bodyMedium)
        }
        if (participantes == null) item {
            EstadoVacioCard("No pudimos cargar los participantes", "Vuelve a intentarlo.")
            TextButton(onClick = reintentar) { Text("Reintentar") }
        } else if (filas.isEmpty()) item {
            EstadoVacioCard("No hay participantes en esta sección", "Aquí aparecerán al cambiar su estado.")
        }
        items(filas, key = { it.usuarioId }) { persona ->
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val nombre = persona.nombre ?: "Participante"
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InicialesPerfil(nombre)
                        Column(Modifier.weight(1f)) {
                            Text(nombre, style = MaterialTheme.typography.titleMedium)
                            persona.karma?.let { Text("Karma $it", style = MaterialTheme.typography.bodySmall) }
                        }
                        AssistChip(onClick = {}, enabled = false, label = { Text(textoEstadoParticipacion(persona.estado)) })
                    }
                    TextButton(onClick = { perfil(persona.usuarioId) }) { Text("Ver perfil") }
                    if (persona.estado == EstadoParticipacion.PENDIENTE && puedeRechazar) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (puedeAceptar) Button(enabled = !procesando, onClick = { resolver(persona.usuarioId, true) }) { Text("Aceptar") }
                            OutlinedButton(enabled = !procesando, onClick = { resolver(persona.usuarioId, false) }) { Text("Rechazar") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PerfilSolicitanteContenido(resultado: Resultado<PerfilSolicitante>?, reintentar: () -> Unit) {
    when (resultado) {
        null -> LinearProgressIndicator(Modifier.fillMaxWidth())
        is Resultado.Error -> {
            EstadoVacioCard("Perfil no disponible", resultado.mensaje)
            TextButton(onClick = reintentar) { Text("Reintentar") }
        }
        is Resultado.Exito -> {
            val perfil = resultado.datos
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                InicialesPerfil(perfil.nombre)
                Column {
                    Text(perfil.nombre, style = MaterialTheme.typography.headlineSmall)
                    Text(textoEstadoParticipacion(perfil.solicitud), style = MaterialTheme.typography.bodyMedium)
                }
            }
            Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Karma", style = MaterialTheme.typography.labelLarge)
                    Text(perfil.karma.toString(), style = MaterialTheme.typography.headlineMedium)
                }
            }
            Text("Lobbies organizados y finalizados: ${perfil.organizados}")
            Text("Actividades completadas: ${perfil.completados}")
        }
    }
}

@Composable
private fun InicialesPerfil(nombre: String) {
    val letras = nombre.trim().split(' ').filter(String::isNotBlank).take(2).joinToString("") { it.take(1).uppercase() }
    Surface(shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primaryContainer) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Text(letras, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Preview(name = "Solicitudes · Light", showBackground = true)
@Preview(name = "Solicitudes · Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SolicitudesPreview() = MyApplicationTheme {
    GestionParticipantesContenido(emptyList(), true, true, false, null, {}, {}, { _, _ -> })
}

@Preview(name = "Perfil · Error", showBackground = true)
@Composable
private fun PerfilErrorPreview() = MyApplicationTheme {
    PerfilSolicitanteContenido(Resultado.Error("Vuelve a intentarlo."), {})
}
