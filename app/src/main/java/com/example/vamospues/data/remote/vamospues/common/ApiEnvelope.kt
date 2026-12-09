package com.example.vamospues.data.remote.vamospues.common

import com.google.gson.JsonElement

data class ApiEnvelope<T>(
    val data: ApiData<T>?,
    val metadata: ApiMetadata? = null,
    @Transient internal val businessData: ApiData<JsonElement>? = null,
)

data class ApiData<T>(
    val success: Boolean,
    val code: String,
    val message: String,
    val payload: T?,
)

data class ApiMetadata(
    val connectedMs: Double? = null,
    val executedMs: Double? = null,
    val elapsedMs: Double? = null,
    val functionPreparedMs: Double? = null,
    val functionExecutedMs: Double? = null,
)
