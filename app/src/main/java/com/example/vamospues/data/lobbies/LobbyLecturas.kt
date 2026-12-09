package com.example.vamospues.data.lobbies

import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.model.Categoria
import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.ResumenLobby

interface LobbyLecturas {
    suspend fun listarCategorias(): ApiCallResult<List<Categoria>>
    suspend fun obtenerCategoria(categoriaId: String): ApiCallResult<Categoria>
    suspend fun listarLobbies(): ApiCallResult<List<ResumenLobby>>
    suspend fun obtenerLobby(lobbyId: String, usuarioId: String): ApiCallResult<DetalleLobbyRemoto>
    suspend fun listarPorCategoria(categoriaId: String): ApiCallResult<List<ResumenLobby>>
    suspend fun listarDetalleAdministrativo(): ApiCallResult<List<ResumenLobby>>
    suspend fun listarPublicosActivos(): ApiCallResult<List<ResumenLobby>>
    suspend fun listarMisLobbies(usuarioId: String): ApiCallResult<List<ResumenLobby>>
}
