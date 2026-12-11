package com.upb.vamospues.data.remote.vamospues.common

internal fun interface VamosPuesCredentialProvider {
    fun obtener(): String?
}
