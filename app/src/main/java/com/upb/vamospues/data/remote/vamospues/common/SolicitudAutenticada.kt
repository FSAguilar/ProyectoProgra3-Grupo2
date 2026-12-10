package com.upb.vamospues.data.remote.vamospues.common

data class SolicitudAutenticada<T>(
    val firebaseToken: String,
    val datos: T,
)
