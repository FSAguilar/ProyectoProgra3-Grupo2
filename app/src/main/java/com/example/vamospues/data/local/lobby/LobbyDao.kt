package com.example.vamospues.data.local.lobby

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LobbyDao {
    @Transaction
    @Query("SELECT * FROM lobbies ORDER BY fechaHora ASC")
    fun observarTodosConRelaciones(): Flow<List<LobbyConRelaciones>>

    @Transaction
    @Query("SELECT * FROM lobbies WHERE id = :lobbyId")
    fun observarPorIdConRelaciones(lobbyId: String): Flow<LobbyConRelaciones?>

    @Transaction
    @Query("SELECT * FROM lobbies WHERE id = :lobbyId")
    suspend fun obtenerPorIdConRelaciones(lobbyId: String): LobbyConRelaciones?

    @Transaction
    @Query("SELECT * FROM lobbies WHERE organizadorId = :organizadorId ORDER BY fechaHora ASC")
    fun observarPorOrganizador(organizadorId: String): Flow<List<LobbyConRelaciones>>

    @Transaction
    @Query(
        """
        SELECT * FROM lobbies
        WHERE id IN (SELECT lobbyId FROM participaciones WHERE usuarioId = :usuarioId)
        ORDER BY fechaHora ASC
        """,
    )
    fun observarPorParticipante(usuarioId: String): Flow<List<LobbyConRelaciones>>

    @Transaction
    @Query(
        """
        SELECT * FROM lobbies
        WHERE visibilidad = :visibilidad AND estado = :estado
        ORDER BY fechaHora ASC
        """,
    )
    fun observarPorVisibilidadYEstado(
        visibilidad: String,
        estado: String,
    ): Flow<List<LobbyConRelaciones>>

    @Query("SELECT * FROM lobbies WHERE id = :lobbyId")
    suspend fun obtenerPorId(lobbyId: String): LobbyEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(lobby: LobbyEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarSiNoExiste(lobby: LobbyEntity)

    @Update
    suspend fun actualizar(lobby: LobbyEntity): Int

    @Query("UPDATE lobbies SET estado = :nuevoEstado WHERE id = :lobbyId")
    suspend fun actualizarEstado(lobbyId: String, nuevoEstado: String): Int

    @Query("DELETE FROM lobbies WHERE id = :lobbyId")
    suspend fun eliminarPorId(lobbyId: String): Int
}
