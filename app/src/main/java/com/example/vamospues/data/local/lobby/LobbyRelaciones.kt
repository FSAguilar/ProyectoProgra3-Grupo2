package com.example.vamospues.data.local.lobby

import androidx.room.Embedded
import androidx.room.Relation

data class ParticipacionConUsuario(
    @Embedded
    val participacion: ParticipacionEntity,
    @Relation(
        parentColumn = "usuarioId",
        entityColumn = "id",
    )
    val usuario: UsuarioEntity,
)

data class LobbyConRelaciones(
    @Embedded
    val lobby: LobbyEntity,
    @Relation(
        parentColumn = "organizadorId",
        entityColumn = "id",
    )
    val organizador: UsuarioEntity,
    @Relation(
        parentColumn = "categoriaId",
        entityColumn = "id",
    )
    val categoria: CategoriaEntity,
    @Relation(
        entity = ParticipacionEntity::class,
        parentColumn = "id",
        entityColumn = "lobbyId",
    )
    val participaciones: List<ParticipacionConUsuario>,
)
