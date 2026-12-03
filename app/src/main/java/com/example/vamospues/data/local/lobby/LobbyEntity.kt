package com.example.vamospues.data.local.lobby

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Entidad permanente de lobby en `vamospues.db`.
 *
 * - [fechaHora]: fecha y hora local del evento en formato ISO-8601 (`yyyy-MM-dd'T'HH:mm:ss`).
 * - [zonaId]: identificador IANA de la zona horaria del evento (por defecto `America/La_Paz`).
 * - [tipoAcceso], [visibilidad], [nivel], [estado]: códigos estables de cadena (no ordinales).
 */
@Entity(
    tableName = "lobbies",
    foreignKeys = [
        ForeignKey(
            entity = UsuarioEntity::class,
            parentColumns = ["id"],
            childColumns = ["organizadorId"],
            onDelete = ForeignKey.RESTRICT,
            onUpdate = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CategoriaEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoriaId"],
            onDelete = ForeignKey.RESTRICT,
            onUpdate = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["organizadorId"]),
        Index(value = ["categoriaId"]),
        Index(value = ["visibilidad", "estado"]),
    ],
)
data class LobbyEntity(
    @PrimaryKey
    val id: String,
    val organizadorId: String,
    val categoriaId: String,
    val titulo: String,
    val descripcion: String,
    val fechaHora: String,
    val zonaId: String,
    val cupoMaximo: Int,
    val tipoAcceso: String,
    val visibilidad: String,
    val codigoInvitacion: String,
    val nivel: String,
    val estado: String,
    val latitud: Double,
    val longitud: Double,
    val nombreLugar: String,
    val direccion: String,
    val referencia: String,
)
