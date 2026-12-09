package com.example.vamospues.data.remote.vamospues.lobbies.write

import com.example.vamospues.data.lobbies.SolicitudCrearLobby
import com.example.vamospues.data.mappers.aCodigo
import java.time.format.DateTimeFormatter

private val FECHA_FORMATTER = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss")

fun SolicitudCrearLobby.aCrearDto(organizadorId: String): CrearLobbyDto = CrearLobbyDto(
    organizadorId = organizadorId,
    categoriaId = categoriaId,
    titulo = titulo,
    descripcion = descripcion,
    fechaHora = fechaHora.format(FECHA_FORMATTER),
    zonaId = "America/La_Paz",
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
    fechaHora = fechaHora.format(FECHA_FORMATTER),
    zonaId = "America/La_Paz",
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
