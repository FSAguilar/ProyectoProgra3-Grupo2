package com.upb.vamospues.ui.screens.reportar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.upb.vamospues.data.remote.vamospues.moderacion.GestionContenidoRepository
import com.upb.vamospues.data.remote.vamospues.moderacion.TipoContenido
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class ReporteRemotoViewModel(private val repository: GestionContenidoRepository) : ViewModel() {
    private val formulario = MutableStateFlow(ReportarUiState())
    val state = formulario.asStateFlow()

    fun motivo(motivo: MotivoReporte) {
        if (!formulario.value.enviando) formulario.value = formulario.value.copy(motivo = motivo)
    }

    fun detalle(texto: String) {
        if (!formulario.value.enviando && texto.codePointCount(0, texto.length) <= 500) {
            formulario.value = formulario.value.copy(detalle = texto)
        }
    }

    fun enviar(tipo: TipoContenido, id: String) {
        val borrador = formulario.value
        val motivo = borrador.motivo ?: return
        if (!borrador.puedeEnviar) return
        formulario.value = borrador.copy(envio = EnvioReporte.ENVIANDO)
        viewModelScope.launch {
            formulario.value = when (val resultado = repository.reportar(tipo, id, motivo.name, borrador.detalle)) {
                is Resultado.Exito -> borrador.copy(envio = EnvioReporte.ENVIADO)
                is Resultado.Error -> borrador.copy(envio = EnvioReporte.ERROR, mensajeError = resultado.mensaje)
            }
        }
    }
}
