package com.upb.vamospues.data.lobbies

import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.model.Categoria
import com.upb.vamospues.model.DetalleLobbyRemoto
import com.upb.vamospues.model.ResumenLobby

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
