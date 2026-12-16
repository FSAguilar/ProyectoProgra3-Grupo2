package com.upb.vamospues.ui.navigation

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.upb.vamospues.data.VamosPuesDependencias
import com.upb.vamospues.ui.screens.admin.AdminRemotoScreen
import com.upb.vamospues.ui.screens.admin.AdminRemotoViewModel
import com.upb.vamospues.model.enums.RolUsuario
import com.upb.vamospues.ui.screens.moderacion.RevisionLocalViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.upb.vamospues.Config
import com.upb.vamospues.data.FakeData
import com.upb.vamospues.model.Usuario
import com.upb.vamospues.model.enums.AccionModeracion
import com.upb.vamospues.model.enums.EstadoReporte
import com.upb.vamospues.model.moderacion.FiltroPalabrasProhibidas
import com.upb.vamospues.ui.components.DemoEstadoSelector
import com.upb.vamospues.ui.screens.admin.AdminScreen
import com.upb.vamospues.ui.screens.admin.AdminTab
import com.upb.vamospues.ui.screens.admin.AdminUiState
import com.upb.vamospues.ui.screens.admin.AdminVista
import com.upb.vamospues.ui.screens.admin.contenidoAdmin
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

private enum class VarianteAdmin(val etiqueta: String) {
    DATOS("Datos"),
    VACIO("Vacío"),
    CARGANDO("Cargando"),
    ERROR("Error"),
}

/**
 * Con sesión real, la cola de revisión solo se compone para un revisor o administrador activo; la
 * comprobación vive en el destino, así que también cubre la navegación directa a [Rutas.ADMIN].
 * Las secciones administrativas y la evidencia de reportes dependen del rol de la cuenta.
 */
fun NavGraphBuilder.adminGraph(usuarioSesion: Usuario? = null) {
    composable(Rutas.ADMIN) {
        if (!Config.modoDemoEnUi()) {
            if (usuarioSesion?.puedeAccederRevision() == true) {
                ModeracionPublicacionesDestino(usuarioSesion.rol == RolUsuario.ADMINISTRADOR)
            } else {
                AccesoRevisionDenegado()
            }
            return@composable
        }
        AdminDestino()
    }
}

@Composable
private fun AccesoRevisionDenegado() {
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    DestinoProvisional("Sin acceso a la revisión") {
        Text("Solo un revisor o administrador con la cuenta activa puede revisar publicaciones.")
        TextButton(onClick = { backDispatcher?.onBackPressed() }) { Text("Volver") }
    }
}

@Composable
private fun AdminDestino() {
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val contenidoBase = remember {
        contenidoAdmin(FakeData.reportes, FakeData.lobbies, FakeData.filtros)
    }
    var variante by rememberSaveable { mutableStateOf(VarianteAdmin.DATOS) }
    var tab by rememberSaveable { mutableStateOf(AdminTab.REPORTES) }
    var vista by remember { mutableStateOf<AdminVista>(AdminVista.Panel) }
    var estadosReportes by remember { mutableStateOf(emptyMap<String, EstadoReporte>()) }
    var lobbiesRevisados by remember { mutableStateOf(emptySet<String>()) }
    var filtrosActivos by remember {
        mutableStateOf(FakeData.filtros.associate { it.id to it.estaActivo() })
    }
    val palabrasIniciales = remember {
        FakeData.filtros.filterIsInstance<FiltroPalabrasProhibidas>()
            .firstOrNull()?.palabrasProhibidas?.joinToString("\n").orEmpty()
    }
    var palabras by rememberSaveable { mutableStateOf(palabrasIniciales) }
    var palabrasGuardadas by rememberSaveable { mutableStateOf(palabrasIniciales) }
    var motivoRechazo by rememberSaveable { mutableStateOf("") }
    var reintentando by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(reintentando) {
        if (reintentando) {
            delay(700.milliseconds)
            variante = VarianteAdmin.DATOS
            reintentando = false
        }
    }

    val contenido = contenidoBase.copy(
        lobbiesPendientes = contenidoBase.lobbiesPendientes.filterNot { it.id in lobbiesRevisados },
    )
    val state: AdminUiState = when (variante) {
        VarianteAdmin.DATOS -> contenido
        VarianteAdmin.VACIO -> AdminUiState.Contenido(emptyList(), emptyList(), emptyList())
        VarianteAdmin.CARGANDO -> AdminUiState.Cargando
        VarianteAdmin.ERROR -> AdminUiState.Error
    }

    AdminScreen(
        state = state,
        administrador = FakeData.administrador,
        tab = tab,
        vista = vista,
        estadosReportes = estadosReportes,
        filtrosActivos = filtrosActivos,
        palabras = palabras,
        palabrasModificadas = palabras != palabrasGuardadas,
        motivoRechazo = motivoRechazo,
        onTabSelected = {
            tab = it
            vista = AdminVista.Panel
            motivoRechazo = ""
        },
        onBack = {
            if (vista == AdminVista.Panel) backDispatcher?.onBackPressed()
            else {
                vista = AdminVista.Panel
                motivoRechazo = ""
            }
        },
        onReporteSelected = { vista = AdminVista.DetalleReporte(it) },
        onAccionReporte = { reporteId, accion ->
            estadosReportes = estadosReportes + (
                reporteId to if (accion == AccionModeracion.DESCARTAR) {
                    EstadoReporte.DESCARTADO
                } else {
                    EstadoReporte.RESUELTO
                }
            )
            vista = AdminVista.Panel
        },
        onAprobarLobby = { lobbiesRevisados = lobbiesRevisados + it },
        onRechazarLobby = {
            motivoRechazo = ""
            vista = AdminVista.RechazoLobby(it)
        },
        onMotivoRechazoChange = { motivoRechazo = it },
        onConfirmarRechazo = {
            if (motivoRechazo.isNotBlank()) {
                lobbiesRevisados = lobbiesRevisados + it
                motivoRechazo = ""
                vista = AdminVista.Panel
            }
        },
        onCancelarRechazo = {
            motivoRechazo = ""
            vista = AdminVista.Panel
        },
        onFiltroActivoChange = { id, activo -> filtrosActivos = filtrosActivos + (id to activo) },
        onPalabrasChange = { palabras = it },
        onGuardarPalabras = { palabrasGuardadas = palabras },
        onReintentar = {
            variante = VarianteAdmin.CARGANDO
            reintentando = true
        },
        selectorDemo = if (Config.modoDemoEnUi()) {
            {
                DemoEstadoSelector(
                    estados = VarianteAdmin.entries.map { it.etiqueta },
                    estadoActual = variante.etiqueta,
                    onEstadoSelected = { etiqueta ->
                        reintentando = false
                        variante = VarianteAdmin.entries.first { it.etiqueta == etiqueta }
                        vista = AdminVista.Panel
                    },
                )
            }
        } else null,
    )
}


@Composable
private fun ModeracionPublicacionesDestino(administrador: Boolean) {
    val contexto = LocalContext.current
    val regreso = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    val revision: RevisionLocalViewModel = viewModel(factory = RevisionLocalViewModel.factory(contexto))
    val moderacion: AdminRemotoViewModel = viewModel(factory = viewModelFactory {
        initializer { AdminRemotoViewModel(VamosPuesDependencias.obtener(contexto).gestionContenido) }
    })
    val cola by revision.uiState.collectAsStateWithLifecycle()
    val enviandoRevision by revision.enviando.collectAsStateWithLifecycle()
    val mensajeRevision by revision.mensaje.collectAsStateWithLifecycle()
    val reportes by moderacion.reportes.collectAsStateWithLifecycle()
    val reporte by moderacion.reporte.collectAsStateWithLifecycle()
    val enviandoReporte by moderacion.operando.collectAsStateWithLifecycle()
    val mensajeReporte by moderacion.mensaje.collectAsStateWithLifecycle()
    AdminRemotoScreen(administrador, cola, enviandoRevision, mensajeRevision, reportes, reporte,
        enviandoReporte, mensajeReporte, revision::revisar, revision::recargar, moderacion::cargar,
        moderacion::seleccionar, moderacion::resolver, { regreso?.onBackPressed() })
}
