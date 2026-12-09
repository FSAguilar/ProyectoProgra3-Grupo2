package com.example.vamospues.data.remote.vamospues.common

import com.example.vamospues.BuildConfig

internal fun interface VamosPuesCredentialProvider {
    fun obtener(): String?
}

internal object VamosPuesDebugCredential : VamosPuesCredentialProvider {
    @Volatile
    private var valor: String? = null

    override fun obtener(): String? = if (BuildConfig.DEBUG) valor else null

    fun guardar(entrada: String): Boolean {
        if (!BuildConfig.DEBUG) return false
        val credencial = entrada.trim()
        if (!credencial.matches(Regex("[A-Za-z0-9._~+/\\-]+=*"))) return false
        valor = credencial
        return true
    }

    fun borrar() {
        valor = null
    }
}
