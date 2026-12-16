package com.upb.vamospues.ui.screens.reportar

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.upb.vamospues.data.VamosPuesDependencias
import com.upb.vamospues.data.remote.vamospues.moderacion.TipoContenido

@Composable
internal fun ReporteRemotoSheet(tipo: TipoContenido, id: String, cerrar: () -> Unit) {
    val contexto = LocalContext.current
    val tienda = remember(tipo, id) { ViewModelStore() }
    val propietario = remember(tienda) {
        object : androidx.lifecycle.ViewModelStoreOwner { override val viewModelStore = tienda }
    }
    DisposableEffect(tienda) { onDispose { tienda.clear() } }
    val vm: ReporteRemotoViewModel = viewModel(viewModelStoreOwner = propietario, factory = viewModelFactory {
        initializer { ReporteRemotoViewModel(VamosPuesDependencias.obtener(contexto).gestionContenido) }
    })
    val estado by vm.state.collectAsStateWithLifecycle()
    ReportarLobbySheet(estado, vm::motivo, vm::detalle, { vm.enviar(tipo, id) }, cerrar,
        tituloFormulario = if (tipo == TipoContenido.LOBBY) "Reportar lobby" else "Reportar mensaje")
}
