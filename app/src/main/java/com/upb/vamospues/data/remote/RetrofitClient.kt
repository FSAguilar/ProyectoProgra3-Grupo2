package com.upb.vamospues.data.remote

import com.upb.vamospues.Config
import com.upb.vamospues.data.remote.vamospues.common.ApiEnvelopeConverter
import com.upb.vamospues.data.remote.vamospues.common.VamosPuesBearerInterceptor
import com.upb.vamospues.data.remote.vamospues.common.VamosPuesCredentialProvider
import com.upb.vamospues.data.remote.vamospues.common.VamosPuesDebugCredential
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

    fun crearVamosPues(): Retrofit = crearVamosPues(vamosPuesUrl) {
        if (Config.MODO_DEMO) null else VamosPuesDebugCredential.obtener()
    }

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
