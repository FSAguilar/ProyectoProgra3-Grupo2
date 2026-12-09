package com.example.vamospues.data.remote.vamospues.common

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonParseException
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import okhttp3.ResponseBody
import retrofit2.Converter
import retrofit2.Retrofit
import java.io.IOException
import java.io.StringReader
import java.lang.reflect.ParameterizedType
import java.lang.reflect.Type

internal class ApiEnvelopeConverter : Converter.Factory() {
    override fun responseBodyConverter(
        type: Type,
        annotations: Array<Annotation>,
        retrofit: Retrofit,
    ): Converter<ResponseBody, *>? {
        if (type !is ParameterizedType || type.rawType != ApiEnvelope::class.java) return null

        return Converter<ResponseBody, ApiEnvelope<*>> { body ->
            val text = body.string()
            try {
                val envelope = decodeEnvelope(parseApiJson(text))
                val data = envelope?.data
                when {
                    data == null -> ApiEnvelope<Any?>(null)
                    !data.success -> ApiEnvelope<Any?>(null, envelope.metadata, data)
                    else -> {
                        val payload = gson.fromJson<Any?>(data.payload, type.actualTypeArguments.single())
                        ApiEnvelope(ApiData(true, data.code, data.message, payload), envelope.metadata)
                    }
                }
            } catch (_: JsonParseException) {
                // Keep the HTTP status available to the executor when a 2xx body is invalid.
                ApiEnvelope<Any?>(null)
            }
        }
    }
}

private val gson = Gson()

internal fun parseApiJson(text: String): JsonElement {
    try {
        JsonReader(StringReader(text)).use { reader ->
            val json = gson.getAdapter(JsonElement::class.java).read(reader)
            if (reader.peek() != JsonToken.END_DOCUMENT) {
                throw JsonParseException("Contenido adicional después del documento JSON")
            }
            return json
        }
    } catch (_: IOException) {
        throw JsonParseException("JSON inválido")
    } catch (_: IllegalStateException) {
        throw JsonParseException("JSON inválido")
    }
}

internal fun decodeEnvelope(json: JsonElement): ApiEnvelope<JsonElement>? {
    val root = json.takeIf { it.isJsonObject }?.asJsonObject ?: return null
    val data = root.get("data")
        ?.takeIf { it.isJsonObject }?.asJsonObject ?: return null
    if (data.get("success")?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive?.isBoolean != true ||
        data.get("code")?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive?.isString != true ||
        data.get("message")?.takeIf { it.isJsonPrimitive }?.asJsonPrimitive?.isString != true ||
        !data.has("payload")
    ) return null

    return ApiEnvelope(
        ApiData(
            data.get("success").asBoolean,
            data.get("code").asString,
            data.get("message").asString,
            data.get("payload").takeUnless { it.isJsonNull },
        ),
        gson.fromJson(root.get("metadata"), ApiMetadata::class.java),
    )
}

internal fun payloadAsJson(payload: Any?): JsonElement? = payload?.let(gson::toJsonTree)
