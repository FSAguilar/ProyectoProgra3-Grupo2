package com.example.vamospues.data.remote.vamospues.common

import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.RequestBody
import okhttp3.Response
import okio.BufferedSink
import java.io.IOException

internal class VamosPuesAccessUnavailable : IOException("Acceso compartido de VamosPues no disponible")
internal class VamosPuesOriginRejected : IOException("Destino de VamosPues fuera del origen configurado")

internal class VamosPuesBearerInterceptor(
    private val baseUrl: HttpUrl,
    private val credencial: VamosPuesCredentialProvider,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val url = request.url
        if (url.scheme != baseUrl.scheme || url.host != baseUrl.host || url.port != baseUrl.port) {
            throw VamosPuesOriginRejected()
        }

        val token = credencial.obtener() ?: throw VamosPuesAccessUnavailable()
        val builder = request.newBuilder().header("Authorization", "Bearer $token")
        if (request.method == "POST") {
            request.body?.let { builder.method(request.method, PostSinReenvio(it)) }
        }
        return chain.proceed(builder.build())
    }
}

// OkHttp también puede repetir un 503 con Retry-After: 0 mediante un follow-up.
private class PostSinReenvio(private val body: RequestBody) : RequestBody() {
    override fun contentType() = body.contentType()
    override fun contentLength() = body.contentLength()
    override fun isDuplex() = body.isDuplex()
    override fun isOneShot() = true
    override fun writeTo(sink: BufferedSink) = body.writeTo(sink)
}
