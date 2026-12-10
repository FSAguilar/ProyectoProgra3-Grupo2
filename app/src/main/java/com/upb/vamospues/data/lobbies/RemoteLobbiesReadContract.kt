package com.upb.vamospues.data.lobbies

import com.upb.vamospues.model.DetalleLobbyRemoto
import com.upb.vamospues.model.ResumenLobby
import com.upb.vamospues.util.Resultado
import kotlinx.coroutines.flow.Flow

interface RemoteLobbiesReadContract {
    fun observarPublicosActivos(): Flow<Resultado<List<ResumenLobby>>>
    fun observarMisLobbies(): Flow<Resultado<List<ResumenLobby>>>
    fun observarLobby(lobbyId: String): Flow<Resultado<DetalleLobbyRemoto?>>
    suspend fun obtenerLobby(lobbyId: String): Resultado<DetalleLobbyRemoto?>
}
