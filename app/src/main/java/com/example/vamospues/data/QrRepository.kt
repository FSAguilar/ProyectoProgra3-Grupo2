package com.example.vamospues.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.vamospues.data.remote.qr.QrApiService
import com.example.vamospues.data.remote.qr.QrRemoteDataSource
import com.example.vamospues.data.remote.qr.esPngValido
import com.example.vamospues.data.remote.qr.validarIdentificadorQrDemo
import com.example.vamospues.util.Resultado
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Repositorio de códigos QR de demostración respaldado por QR Server REST.
 *
 * No almacena bitmaps en Room; opcionalmente usa caché en archivos dentro de [cacheDir]
 * y ejecuta la lectura/escritura de archivos y decodificación fuera del hilo principal.
 */
class QrRepository(
    private val remoteDataSource: QrRemoteDataSource = QrRemoteDataSource.crear(),
    private val cacheDir: File? = null,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val bitmapDecoder: (ByteArray) -> Bitmap? = { bytes ->
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    },
) {
    suspend fun obtenerQrPng(
        identificadorPublico: String,
        forzarRecarga: Boolean = false,
    ): Resultado<ByteArray> {
        val datoLimpio = identificadorPublico.trim()
        val errorValidacion = validarIdentificadorQrDemo(datoLimpio)
        if (errorValidacion != null) {
            return Resultado.Error(errorValidacion)
        }

        if (!forzarRecarga) {
            val enCache = leerCacheSiValida(datoLimpio)
            if (enCache != null) {
                return Resultado.Exito(enCache)
            }
        }

        val resultado = remoteDataSource.descargarQrPng(
            identificadorPublico = datoLimpio,
            size = QrApiService.TAMANO_DEFECTO,
        )
        if (resultado is Resultado.Exito) {
            guardarEnCacheSiAplica(datoLimpio, resultado.datos)
        }
        return resultado
    }

    suspend fun obtenerQrArchivo(
        identificadorPublico: String,
        forzarRecarga: Boolean = false,
    ): Resultado<File> {
        val directorio = cacheDir
            ?: return Resultado.Error("La caché de archivos QR no está configurada.")

        return when (val resultado = obtenerQrPng(identificadorPublico, forzarRecarga)) {
            is Resultado.Error -> resultado
            is Resultado.Exito -> {
                val datoLimpio = identificadorPublico.trim()
                val archivo = archivoCachePara(directorio, datoLimpio)
                withContext(ioDispatcher) {
                    try {
                        if (!archivo.exists() || archivo.length() == 0L) {
                            escribirArchivoAtomico(archivo, resultado.datos)
                        }
                        Resultado.Exito(archivo)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: IOException) {
                        Resultado.Error("No se pudo guardar el archivo QR en caché.")
                    }
                }
            }
        }
    }

    suspend fun decodificarQrBitmap(pngBytes: ByteArray): Resultado<Bitmap> {
        if (!esPngValido(pngBytes)) {
            return Resultado.Error("Los bytes proporcionados no corresponden a un PNG válido.")
        }
        return withContext(defaultDispatcher) {
            try {
                val bitmap = bitmapDecoder(pngBytes)
                if (bitmap == null) {
                    Resultado.Error("No se pudo decodificar la imagen PNG del código QR.")
                } else {
                    Resultado.Exito(bitmap)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: RuntimeException) {
                Resultado.Error("No se pudo decodificar la imagen PNG del código QR.")
            }
        }
    }

    suspend fun obtenerQrBitmap(
        identificadorPublico: String,
        forzarRecarga: Boolean = false,
    ): Resultado<Bitmap> {
        return when (val resultado = obtenerQrPng(identificadorPublico, forzarRecarga)) {
            is Resultado.Error -> resultado
            is Resultado.Exito -> decodificarQrBitmap(resultado.datos)
        }
    }

    suspend fun limpiarCache(): Resultado<Unit> {
        val directorio = cacheDir ?: return Resultado.Exito(Unit)
        return withContext(ioDispatcher) {
            try {
                if (directorio.exists()) {
                    directorio.listFiles()
                        ?.filter { it.isFile && (it.name.endsWith(".png") || it.name.endsWith(".tmp")) }
                        ?.forEach { it.delete() }
                }
                Resultado.Exito(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                Resultado.Error("No se pudo limpiar la caché de archivos QR.")
            } catch (_: SecurityException) {
                Resultado.Error("No se tiene permiso para limpiar la caché de archivos QR.")
            }
        }
    }

    private suspend fun leerCacheSiValida(datoLimpio: String): ByteArray? {
        val directorio = cacheDir ?: return null
        return withContext(ioDispatcher) {
            try {
                val archivo = archivoCachePara(directorio, datoLimpio)
                if (!archivo.exists() || !archivo.isFile) return@withContext null
                val bytes = archivo.readBytes()
                if (esPngValido(bytes)) {
                    bytes
                } else {
                    archivo.delete()
                    null
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            }
        }
    }

    private suspend fun guardarEnCacheSiAplica(datoLimpio: String, bytes: ByteArray) {
        val directorio = cacheDir ?: return
        withContext(ioDispatcher) {
            try {
                escribirArchivoAtomico(archivoCachePara(directorio, datoLimpio), bytes)
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                // La caché de archivos es opcional; si falla no invalida el resultado descargado.
            } catch (_: SecurityException) {
            }
        }
    }

    private fun escribirArchivoAtomico(destino: File, bytes: ByteArray) {
        val carpeta = destino.parentFile
        if (carpeta != null && !carpeta.exists() && !carpeta.mkdirs()) {
            throw IOException("No se pudo crear el directorio de caché QR.")
        }
        val temporal = File(destino.parentFile, "${destino.name}.tmp")
        temporal.writeBytes(bytes)
        if (destino.exists()) {
            destino.delete()
        }
        if (!temporal.renameTo(destino)) {
            destino.writeBytes(bytes)
            temporal.delete()
        }
    }

    private fun archivoCachePara(directorio: File, datoLimpio: String): File {
        val clave = "${QrApiService.TAMANO_DEFECTO}:${QrApiService.FORMATO_PNG}:$datoLimpio"
        val hash = MessageDigest.getInstance("SHA-256")
            .digest(clave.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
        return File(directorio, "qr_$hash.png")
    }
}
