package com.example.vamospues.data.lobbies

import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.ResumenLobby
import com.example.vamospues.util.Resultado
import kotlinx.coroutines.flow.Flow

interface RemoteLobbiesReadContract {
    fun observarPublicosActivos(): Flow<Resultado<List<ResumenLobby>>>
    fun observarMisLobbies(): Flow<Resultado<List<ResumenLobby>>>
    fun observarLobby(lobbyId: String): Flow<Resultado<DetalleLobbyRemoto?>>
    suspend fun obtenerLobby(lobbyId: String): Resultado<DetalleLobbyRemoto?>
}
