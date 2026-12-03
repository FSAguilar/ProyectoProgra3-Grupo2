package com.example.vamospues.data.remote.qr

import com.example.vamospues.data.remote.RetrofitClient
import com.example.vamospues.util.Resultado
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException

private const val MAX_LONGITUD_DATO = 120
private const val MAX_QR_BYTES = 2 * 1024 * 1024
private const val TAMANO_MINIMO_PNG = 33
private const val LONGITUD_IHDR = 13

private val FIRMA_PNG = byteArrayOf(
    0x89.toByte(),
    0x50,
    0x4E,
    0x47,
    0x0D,
    0x0A,
    0x1A,
    0x0A,
)

private val CHUNK_IHDR = byteArrayOf(
    0x49, // 'I'
    0x48, // 'H'
    0x44, // 'D'
    0x52, // 'R'
)

private val REGEX_COORDENADAS = Regex("""-?\d{1,3}\.\d+\s*,\s*-?\d{1,3}\.\d+""")
private val REGEX_JWT = Regex("""\beyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}""")
private val PALABRAS_SENSIBLES = listOf(
    "token",
    "password",
    "contrasena",
    "contraseña",
    "secret",
    "bearer",
    "apikey",
    "api_key",
    "codigo_invitacion",
    "codigoinvitacion",
    "credencial",
)

/**
 * Fuente remota para descargar códigos QR PNG de demostración desde QR Server.
 */
class QrRemoteDataSource(
    private val api: QrApiService = apiServicio,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun descargarQrPng(
        identificadorPublico: String,
        size: String = QrApiService.TAMANO_DEFECTO,
    ): Resultado<ByteArray> {
        val datoLimpio = identificadorPublico.trim()
        val errorValidacion = validarIdentificadorQrDemo(datoLimpio)
        if (errorValidacion != null) {
            return Resultado.Error(errorValidacion)
        }

        return withContext(ioDispatcher) {
            try {
                val body = api.generarQrPng(
                    data = datoLimpio,
                    size = size,
                    format = QrApiService.FORMATO_PNG,
                )
                body.use { responseBody ->
                    val contentType = responseBody.contentType()
                    if (contentType != null) {
                        val mime = "${contentType.type}/${contentType.subtype}".lowercase(Locale.ROOT)
                        if (mime != "image/png" && mime != "application/octet-stream") {
                            return@withContext Resultado.Error(
                                "La respuesta del servidor no corresponde a una imagen PNG.",
                            )
                        }
                    }

                    val contentLength = responseBody.contentLength()
                    if (contentLength > MAX_QR_BYTES) {
                        return@withContext Resultado.Error(
                            "La imagen QR recibida excede el tamaño máximo permitido.",
                        )
                    }

                    val bytes = responseBody.bytes()
                    if (bytes.isEmpty()) {
                        return@withContext Resultado.Error(
                            "El servidor devolvió una respuesta vacía al generar el QR.",
                        )
                    }
                    if (bytes.size > MAX_QR_BYTES) {
                        return@withContext Resultado.Error(
                            "La imagen QR recibida excede el tamaño máximo permitido.",
                        )
                    }
                    if (!esPngValido(bytes)) {
                        return@withContext Resultado.Error(
                            "La respuesta recibida no contiene un PNG válido.",
                        )
                    }

                    Resultado.Exito(bytes)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                cerrarSilenciosamente(e)
                Resultado.Error("Error HTTP ${e.code()} al generar el código QR.")
            } catch (_: IOException) {
                Resultado.Error("Error de conexión al generar el código QR.")
            } catch (_: RuntimeException) {
                Resultado.Error("No se pudo procesar la respuesta del servicio QR.")
            }
        }
    }

    private fun cerrarSilenciosamente(exception: HttpException) {
        try {
            exception.response()?.errorBody()?.close()
        } catch (_: Exception) {
        }
    }

    companion object {
        private val apiServicio: QrApiService by lazy {
            RetrofitClient.crear(QrApiService.BASE_URL).create(QrApiService::class.java)
        }

        fun crear(
            api: QrApiService = apiServicio,
            ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
        ): QrRemoteDataSource = QrRemoteDataSource(
            api = api,
            ioDispatcher = ioDispatcher,
        )
    }
}

internal fun validarIdentificadorQrDemo(dato: String): String? {
    if (dato.isEmpty()) {
        return "El identificador público de demostración no puede estar vacío."
    }
    if (dato.length > MAX_LONGITUD_DATO) {
        return "El identificador de demostración excede el máximo de $MAX_LONGITUD_DATO caracteres."
    }
    if (dato.any { it.isISOControl() }) {
        return "El identificador de demostración contiene caracteres no permitidos."
    }
    if (REGEX_COORDENADAS.containsMatchIn(dato)) {
        return "No se permite enviar coordenadas al proveedor externo de QR."
    }
    if (REGEX_JWT.containsMatchIn(dato)) {
        return "No se permite enviar tokens al proveedor externo de QR."
    }
    val enMinusculas = dato.lowercase(Locale.ROOT)
    if (PALABRAS_SENSIBLES.any { enMinusculas.contains(it) }) {
        return "No se permite enviar credenciales, contraseñas ni códigos privados al proveedor QR."
    }
    return null
}

internal fun esPngValido(bytes: ByteArray): Boolean {
    if (bytes.size < TAMANO_MINIMO_PNG) return false
    for (i in FIRMA_PNG.indices) {
        if (bytes[i] != FIRMA_PNG[i]) return false
    }
    val ihdrLength = ((bytes[8].toInt() and 0xFF) shl 24) or
        ((bytes[9].toInt() and 0xFF) shl 16) or
        ((bytes[10].toInt() and 0xFF) shl 8) or
        (bytes[11].toInt() and 0xFF)
    if (ihdrLength != LONGITUD_IHDR) return false
    for (i in CHUNK_IHDR.indices) {
        if (bytes[12 + i] != CHUNK_IHDR[i]) return false
    }
    return true
}
