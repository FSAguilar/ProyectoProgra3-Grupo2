package com.upb.vamospues.data.remote

import com.upb.vamospues.data.auth.NotificadorAccesoRestringido
import java.io.IOException
import com.upb.vamospues.data.remote.vamospues.common.ApiEnvelopeConverter
import com.upb.vamospues.data.remote.vamospues.common.VamosPuesBearerInterceptor
import com.upb.vamospues.data.remote.vamospues.common.VamosPuesCredentialProvider
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object RetrofitClient {
    private val cliente = OkHttpClient()
    private val vamosPuesUrl = "https://cwey99ozok.g1.gateway.sqlite.cloud/v2/".toHttpUrl()

    fun crear(baseUrl: String): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(cliente)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    fun crearVamosPues(): Retrofit = crearVamosPuesSinAuth()

    internal fun crearVamosPuesAutenticado(
        notificador: NotificadorAccesoRestringido? = null,
        baseUrl: HttpUrl = vamosPuesUrl,
    ): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(
            cliente.newBuilder()
                .followRedirects(false)
                .followSslRedirects(false)
                .retryOnConnectionFailure(false)
                .addInterceptor { chain ->
                    val request = chain.request()
                    val url = request.url
                    val prefijo = baseUrl.encodedPath + "functions/vp2-"
                    if (request.method != "POST" || url.scheme != baseUrl.scheme ||
                        url.host != baseUrl.host || url.port != baseUrl.port || url.query != null ||
                        !url.encodedPath.startsWith(prefijo) ||
                        !url.encodedPath.removePrefix(prefijo).matches(Regex("[a-z0-9-]+")) ||
                        request.header("Authorization") != null
                    ) throw IOException("Solicitud fuera de la API autenticada de VamosPues.")
                    chain.proceed(request).also { response ->
                        if (response.code == 403) notificador?.notificarAccesoRestringido()
                    }
                }
                .build(),
        )
        .addConverterFactory(ApiEnvelopeConverter())
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    fun crearVamosPuesSinAuth(baseUrl: HttpUrl = vamosPuesUrl): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(
            cliente.newBuilder()
                .followRedirects(false)
                .followSslRedirects(false)
                .retryOnConnectionFailure(false)
                .build()
        )
        .addConverterFactory(ApiEnvelopeConverter())
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    internal fun crearVamosPues(
        baseUrl: HttpUrl,
        credencial: VamosPuesCredentialProvider,
    ): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(
            cliente.newBuilder()
                .followRedirects(false)
                .followSslRedirects(false)
                .retryOnConnectionFailure(false)
                .addInterceptor(VamosPuesBearerInterceptor(baseUrl, credencial))
                .build()
        )
        .addConverterFactory(ApiEnvelopeConverter())
        .addConverterFactory(GsonConverterFactory.create())
        .build()
}
