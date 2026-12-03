package com.example.vamospues.data.remote.qr

import com.example.vamospues.data.remote.RetrofitClient
import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Streaming

/**
 * Servicio REST de QR Server para generar códigos QR PNG de demostración.
 *
 * Solo admite identificadores públicos o ficticios. El código QR generado es únicamente
 * demostrativo y no constituye una verificación real de asistencia.
 */
interface QrApiService {
    @Streaming
    @GET("create-qr-code/")
    suspend fun generarQrPng(
        @Query("data") data: String,
        @Query("size") size: String = TAMANO_DEFECTO,
        @Query("format") format: String = FORMATO_PNG,
    ): ResponseBody

    companion object {
        const val BASE_URL = "https://api.qrserver.com/v1/"
        const val TAMANO_DEFECTO = "250x250"
        const val FORMATO_PNG = "png"

        fun crear(baseUrl: String = BASE_URL): QrApiService =
            RetrofitClient.crear(baseUrl).create(QrApiService::class.java)
    }
}
