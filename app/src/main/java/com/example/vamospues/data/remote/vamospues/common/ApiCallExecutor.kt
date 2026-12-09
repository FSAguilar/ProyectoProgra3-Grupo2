package com.example.vamospues.data.remote.vamospues.common

import com.google.gson.JsonElement
import com.google.gson.JsonParseException
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException

sealed interface ApiCallResult<out T> {
    val httpStatus: Int?

    data class Success<T>(
        override val httpStatus: Int,
        val data: ApiData<T>,
        val metadata: ApiMetadata?,
    ) : ApiCallResult<T>

    data class Failure(
        val kind: ApiFailureKind,
        override val httpStatus: Int? = null,
        val data: ApiData<JsonElement>? = null,
        val metadata: ApiMetadata? = null,
    ) : ApiCallResult<Nothing>
}

enum class ApiFailureKind {
    BUSINESS,
    GATEWAY,
    INVALID_JSON,
    IO,
    ACCESS_UNAVAILABLE,
    ORIGIN_REJECTED,
}

object ApiCallExecutor {
    suspend fun <T> execute(call: suspend () -> Response<ApiEnvelope<T>>): ApiCallResult<T> {
        var status: Int? = null
        return try {
            val response = call()
            status = response.code()
            if (response.isSuccessful) {
                val envelope = response.body()
                val data = envelope?.data
                val businessData = envelope?.businessData
                when {
                    businessData != null -> ApiCallResult.Failure(
                        ApiFailureKind.BUSINESS, status, businessData, envelope.metadata,
                    )
                    data == null -> ApiCallResult.Failure(ApiFailureKind.INVALID_JSON, status)
                    data.success -> ApiCallResult.Success(status, data, envelope.metadata)
                    else -> {
                        val rawPayload = payloadAsJson(data.payload)
                        ApiCallResult.Failure(
                            ApiFailureKind.BUSINESS,
                            status,
                            ApiData(false, data.code, data.message, rawPayload),
                            envelope.metadata,
                        )
                    }
                }
            } else {
                executeHttpError(response)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: VamosPuesAccessUnavailable) {
            ApiCallResult.Failure(ApiFailureKind.ACCESS_UNAVAILABLE)
        } catch (_: VamosPuesOriginRejected) {
            ApiCallResult.Failure(ApiFailureKind.ORIGIN_REJECTED)
        } catch (_: JsonParseException) {
            ApiCallResult.Failure(ApiFailureKind.INVALID_JSON, status)
        } catch (_: IOException) {
            ApiCallResult.Failure(ApiFailureKind.IO, status)
        }
    }

    private fun executeHttpError(response: Response<*>): ApiCallResult.Failure {
        val status = response.code()
        val body = response.errorBody() ?: return ApiCallResult.Failure(ApiFailureKind.GATEWAY, status)
        val contentType = body.contentType()
        val text = body.string()
        if (text.isBlank()) return ApiCallResult.Failure(ApiFailureKind.GATEWAY, status)

        val isJson = contentType?.subtype?.let { it == "json" || it.endsWith("+json") } == true
        val looksLikeEnvelope = text.trimStart().startsWith("{")
        if (!isJson && !looksLikeEnvelope) return ApiCallResult.Failure(ApiFailureKind.GATEWAY, status)

        val envelope = decodeEnvelope(parseApiJson(text))
        val kind = if (envelope?.data?.success == false) ApiFailureKind.BUSINESS else ApiFailureKind.GATEWAY
        return ApiCallResult.Failure(kind, status, envelope?.data, envelope?.metadata)
    }
}
