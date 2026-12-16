package com.upb.vamospues.ui.screens.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upb.vamospues.data.remote.vamospues.moderacion.DecisionReporte
import com.upb.vamospues.data.remote.vamospues.moderacion.GestionContenidoRepository
import com.upb.vamospues.data.remote.vamospues.moderacion.ReporteRemoto
import com.upb.vamospues.data.remote.vamospues.moderacion.ReportesRemotos
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class AdminRemotoViewModel(private val repository: GestionContenidoRepository) : ViewModel() {
    private val lista = MutableStateFlow<Resultado<ReportesRemotos>?>(null)
    val reportes = lista.asStateFlow()
    private val detalle = MutableStateFlow<Resultado<ReporteRemoto>?>(null)
    val reporte = detalle.asStateFlow()
    private val proceso = MutableStateFlow(false)
    val operando = proceso.asStateFlow()
    private val aviso = MutableStateFlow<String?>(null)
    val mensaje = aviso.asStateFlow()
    private var consulta: Job? = null
    private var pagina: Job? = null
    private var idActual: String? = null

    fun cargar(mas: Boolean = false) {
        if (pagina?.isActive == true) {
            if (mas) return
            pagina?.cancel()
        }
        val anterior = if (mas) (lista.value as? Resultado.Exito)?.datos else null
        if (mas && anterior?.siguiente == null) return
        if (!mas) lista.value = null
        pagina = viewModelScope.launch {
            when (val resultado = repository.reportes(anterior?.siguiente)) {
                is Resultado.Error -> if (anterior == null) lista.value = resultado else aviso.value = resultado.mensaje
                is Resultado.Exito -> lista.value = Resultado.Exito(resultado.datos.copy(
                    reportes = anterior?.reportes.orEmpty() + resultado.datos.reportes,
                ))
            }
        }
    }

    fun seleccionar(id: String?) {
        consulta?.cancel()
        idActual = id
        detalle.value = null
        aviso.value = null
        if (id != null) consulta = viewModelScope.launch { detalle.value = repository.reporte(id) }
    }

    fun resolver(id: String, accion: DecisionReporte, motivo: String) {
        if (proceso.value || motivo.isBlank()) return
        proceso.value = true
        aviso.value = null
        viewModelScope.launch {
            try {
                when (val resultado = repository.resolver(id, accion, motivo)) {
                    is Resultado.Error -> aviso.value = resultado.mensaje
                    is Resultado.Exito -> {
                        if (idActual == id) detalle.value = repository.reporte(id)
                        cargar()
                        aviso.value = "Reporte actualizado"
                    }
                }
            } finally {
                proceso.value = false
            }
        }
    }
}
