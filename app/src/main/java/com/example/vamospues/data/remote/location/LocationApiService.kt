package com.example.vamospues.data.remote.location

import okhttp3.ResponseBody
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Streaming

internal const val PAIS_GEOAPIFY = "bo"
internal const val LIMITE_GEOAPIFY = 5
private const val PARAMETROS_BUSQUEDA =
    "filter=countrycode:$PAIS_GEOAPIFY&format=json&limit=$LIMITE_GEOAPIFY"

interface LocationApiService {
    @GET("v1/geocode/search?$PARAMETROS_BUSQUEDA")
    suspend fun buscar(
        @Query("text") texto: String,
        @Query("apiKey") apiKey: String,
    ): LocationResultsDto

    @GET("v1/geocode/autocomplete?$PARAMETROS_BUSQUEDA")
    suspend fun autocompletar(
        @Query("text") texto: String,
        @Query("apiKey") apiKey: String,
    ): LocationResultsDto

    @Streaming
    @GET("v1/staticmap?format=png")
    suspend fun mapaEstatico(
        @Query("center") centro: String,
        @Query("zoom") zoom: Double,
        @Query("width") ancho: Int,
        @Query("height") alto: Int,
        @Query("style") estilo: String,
        @Query("marker") marcador: String,
        @Query("apiKey") apiKey: String,
    ): ResponseBody
}
