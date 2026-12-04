package com.example.vamospues.data.local.lobby

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoriaDao {
    @Query("SELECT * FROM categorias ORDER BY nombre ASC")
    fun observarTodas(): Flow<List<CategoriaEntity>>

    @Query("SELECT * FROM categorias WHERE id = :id")
    fun observarPorId(id: String): Flow<CategoriaEntity?>

    @Query("SELECT * FROM categorias WHERE id = :id")
    suspend fun obtenerPorId(id: String): CategoriaEntity?

    @Query("SELECT COUNT(*) FROM categorias")
    suspend fun contar(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertar(categoria: CategoriaEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertarTodasSiNoExisten(categorias: List<CategoriaEntity>)

    @Update
    suspend fun actualizar(categoria: CategoriaEntity): Int

    @Query("DELETE FROM categorias WHERE id = :id")
    suspend fun eliminarPorId(id: String): Int
}
