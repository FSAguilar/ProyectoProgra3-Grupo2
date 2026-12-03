package com.example.vamospues.data.local.lobby

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ParticipacionDao {
    @Query("SELECT * FROM participaciones WHERE lobbyId = :lobbyId ORDER BY fechaUnion ASC")
    fun observarPorLobby(lobbyId: String): Flow<List<ParticipacionEntity>>

    @Query("SELECT * FROM participaciones WHERE usuarioId = :usuarioId ORDER BY fechaUnion DESC")
    fun observarPorUsuario(usuarioId: String): Flow<List<ParticipacionEntity>>

    @Query("SELECT * FROM participaciones")
    fun observarTodas(): Flow<List<ParticipacionEntity>>

    @Query("SELECT * FROM participaciones WHERE lobbyId = :lobbyId AND usuarioId = :usuarioId")
    suspend fun obtener(lobbyId: String, usuarioId: String): ParticipacionEntity?

    @Query("SELECT COUNT(*) FROM participaciones WHERE lobbyId = :lobbyId AND estado = :estadoConfirmada")
    suspend fun contarConfirmadas(lobbyId: String, estadoConfirmada: String = "CONFIRMADA"): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(participacion: ParticipacionEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarSiNoExiste(participacion: ParticipacionEntity)

    @Update
    suspend fun actualizar(participacion: ParticipacionEntity): Int

    @Query("DELETE FROM participaciones WHERE lobbyId = :lobbyId AND usuarioId = :usuarioId")
    suspend fun eliminar(lobbyId: String, usuarioId: String): Int
}
