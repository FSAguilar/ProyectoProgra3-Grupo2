package com.example.vamospues.data.remote.location

import com.example.vamospues.BuildConfig
import com.example.vamospues.data.mappers.aResultadoBusqueda
import com.example.vamospues.data.mappers.coordenadasValidas
import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.model.LocationSearchResult
import com.example.vamospues.model.Ubicacion
import com.example.vamospues.util.Resultado
import com.google.gson.JsonParseException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

class LocationRemoteDataSource(
    private val api: LocationApiService,
    private val apiMapas: LocationApiService,
    private val apiKey: String,
) {
    suspend fun buscar(texto: String): Resultado<List<LocationSearchResult>> =
        consultar(texto, api::buscar)

    suspend fun autocompletar(texto: String): Resultado<List<LocationSearchResult>> =
        consultar(texto, api::autocompletar)

    /** Llamar únicamente para un lugar público elegido explícitamente por el usuario. */
    suspend fun mapaEstaticoDeLugarPublico(
        ubicacion: Ubicacion,
        zoom: Double = 16.0,
        ancho: Int = 600,
        alto: Int = 400,
    ): Resultado<ByteArray> {
        if (!coordenadasValidas(ubicacion.latitud, ubicacion.longitud) ||
            zoom !in 1.0..20.0 || ancho !in 1..4096 || alto !in 1..4096
        ) {
            return Resultado.Error("Los parámetros del mapa no son válidos.")
        }

        val centro = "lonlat:${ubicacion.longitud},${ubicacion.latitud}"
        return ejecutar {
            apiMapas.mapaEstatico(
                centro = centro,
                zoom = zoom,
                ancho = ancho,
                alto = alto,
                estilo = "osm-bright",
                marcador = "$centro;type:material;size:42",
                apiKey = apiKey,
            ).use { imagen ->
                if (imagen.contentType()?.type != "image") {
                    throw IllegalArgumentException()
                }
                withContext(Dispatchers.IO) { imagen.bytes() }.also {
                    require(it.isNotEmpty())
                }
            }
        }
    }

    private suspend fun consultar(
        texto: String,
        peticion: suspend (String, String) -> LocationResultsDto,
    ): Resultado<List<LocationSearchResult>> {
        val consulta = texto.trim()
        if (consulta.isEmpty()) return Resultado.Exito(emptyList())

        return ejecutar {
            val resultados = requireNotNull(peticion(consulta, apiKey).results)
            resultados.mapNotNull { it?.aResultadoBusqueda() }
        }
    }

    private suspend fun <T> ejecutar(peticion: suspend () -> T): Resultado<T> {
        if (apiKey.isBlank()) return Resultado.Error("Falta configurar la clave de Geoapify.")

        return try {
            Resultado.Exito(peticion())
        } catch (error: CancellationException) {
            throw error
        } catch (error: HttpException) {
            val codigo = error.code()
            val mensaje = when (codigo) {
                401, 403 -> "Geoapify rechazó la clave o sus permisos (HTTP $codigo)."
                else -> "Geoapify devolvió un error HTTP $codigo."
            }
            Resultado.Error(mensaje)
        } catch (_: JsonParseException) {
            respuestaInvalida()
        } catch (_: IllegalStateException) {
            respuestaInvalida()
        } catch (_: IllegalArgumentException) {
            respuestaInvalida()
        } catch (_: IOException) {
            Resultado.Error("No se pudo completar la lectura de Geoapify.")
        }
    }

    private fun respuestaInvalida() = Resultado.Error("Geoapify devolvió una respuesta inválida.")

    companion object {
        private const val BASE_URL = "https://api.geoapify.com/"
        private const val BASE_URL_MAPAS = "https://maps.geoapify.com/"

        private val servicioGeocodificacion by lazy {
            RetrofitClient.crear(BASE_URL).create(LocationApiService::class.java)
        }

        private val servicioMapasEstaticos by lazy {
            RetrofitClient.crear(BASE_URL_MAPAS).create(LocationApiService::class.java)
        }

        fun crear(): LocationRemoteDataSource = LocationRemoteDataSource(
            api = servicioGeocodificacion,
            apiMapas = servicioMapasEstaticos,
            apiKey = BuildConfig.GEOAPIFY_API_KEY,
        )
    }
}
