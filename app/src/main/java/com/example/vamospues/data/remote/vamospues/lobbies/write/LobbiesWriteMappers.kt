package com.example.vamospues.data.remote.vamospues.lobbies.write

import com.example.vamospues.data.lobbies.SolicitudCrearLobby
import com.example.vamospues.data.mappers.CodigosEstado
import com.example.vamospues.data.mappers.aCodigo
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val zonaServidor = ZoneId.of(CodigosEstado.ZONA_BOLIVIA)

private val FECHA_FORMATTER = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss")

fun SolicitudCrearLobby.aCrearDto(organizadorId: String): CrearLobbyDto = CrearLobbyDto(
    organizadorId = organizadorId,
    categoriaId = categoriaId,
    titulo = titulo,
    descripcion = descripcion,
    fechaHora = fechaEnZonaServidor(),
    zonaId = zonaServidor.id,
    cupoMaximo = cupoMaximo,
    tipoAcceso = tipoAcceso.aCodigo(),
    visibilidad = visibilidad.aCodigo(),
    nivel = nivel.aCodigo(),
    latitud = ubicacion.latitud,
    longitud = ubicacion.longitud,
    nombreLugar = ubicacion.nombreLugar,
    direccion = ubicacion.direccion.ifBlank { null },
    referencia = ubicacion.referencia.ifBlank { null },
)

fun SolicitudCrearLobby.aActualizarDto(): ActualizarLobbyDto = ActualizarLobbyDto(
    categoriaId = categoriaId,
    titulo = titulo,
    descripcion = descripcion,
    fechaHora = fechaEnZonaServidor(),
    zonaId = zonaServidor.id,
    cupoMaximo = cupoMaximo,
    tipoAcceso = tipoAcceso.aCodigo(),
    visibilidad = visibilidad.aCodigo(),
    nivel = nivel.aCodigo(),
    latitud = ubicacion.latitud,
    longitud = ubicacion.longitud,
    nombreLugar = ubicacion.nombreLugar,
    direccion = ubicacion.direccion.ifBlank { null },
    referencia = ubicacion.referencia.ifBlank { null },
)

private fun SolicitudCrearLobby.fechaEnZonaServidor(): String =
    fechaHora.atZone(zona).withZoneSameInstant(zonaServidor).format(FECHA_FORMATTER)
