package com.example.vamospues.data.local.lobby

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * Entidad permanente de participación de un usuario en un lobby.
 *
 * Clave primaria compuesta `(lobbyId, usuarioId)`.
 * - [fechaUnion]: instante UTC en formato ISO-8601 (`Instant.toString()`), convertido a la zona
 *   del evento al rehidratar.
 * - [estado]: código estable de `EstadoParticipacion`.
 */
@Entity(
    tableName = "participaciones",
    primaryKeys = ["lobbyId", "usuarioId"],
    foreignKeys = [
        ForeignKey(
            entity = LobbyEntity::class,
            parentColumns = ["id"],
            childColumns = ["lobbyId"],
            onDelete = ForeignKey.CASCADE,
            onUpdate = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = UsuarioEntity::class,
            parentColumns = ["id"],
            childColumns = ["usuarioId"],
            onDelete = ForeignKey.RESTRICT,
            onUpdate = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["lobbyId"]),
        Index(value = ["usuarioId"]),
    ],
)
data class ParticipacionEntity(
    val lobbyId: String,
    val usuarioId: String,
    val fechaUnion: String,
    val estado: String,
    val checkInRealizado: Boolean,
)
