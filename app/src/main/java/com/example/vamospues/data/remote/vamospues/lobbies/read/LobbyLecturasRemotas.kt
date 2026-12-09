package com.example.vamospues.data.remote.vamospues.lobbies.read

import com.example.vamospues.data.lobbies.LobbyLecturas
import com.example.vamospues.data.mappers.aDetalle
import com.example.vamospues.data.mappers.aDominio
import com.example.vamospues.data.mappers.aResumen
import com.example.vamospues.data.remote.vamospues.categorias.CategoriasRemoteDataSource
import com.example.vamospues.data.remote.vamospues.common.ApiCallResult
import com.example.vamospues.model.Categoria
import com.example.vamospues.model.DetalleLobbyRemoto
import com.example.vamospues.model.ResumenLobby

/**
 * Implementación remota de [LobbyLecturas] (P-09B.1). Solo lee: no conoce sesión, cachés ni
 * comandos. El actor se recibe como parámetro y el servidor decide la visibilidad.
 * Un elemento inválido invalida la respuesta completa como error de contrato.
 */
class LobbyLecturasRemotas(
    private val categorias: CategoriasRemoteDataSource,
    private val lobbies: LobbiesLecturaRemoteDataSource,
) : LobbyLecturas {

    override suspend fun listarCategorias(): ApiCallResult<List<Categoria>> =
        categorias.listar().mapearLectura { lista -> lista.map { requireNotNull(it).aDominio() } }

    override suspend fun obtenerCategoria(categoriaId: String): ApiCallResult<Categoria> =
        categorias.obtener(categoriaId).mapearLectura { dto ->
            dto.aDominio().also { require(it.id == categoriaId) { "La categoría devuelta no coincide" } }
        }

    /** Administrativo: incluye pendientes. No usar para Explorar. */
    override suspend fun listarLobbies(): ApiCallResult<List<ResumenLobby>> =
        lobbies.listarLobbies().mapearLectura { lista -> lista.map { requireNotNull(it).aResumen() } }

    /** 404 `LOBBY_NOT_FOUND` se conserva como Failure; ver [esLobbyNoEncontrado] y [aResultadoDetalle]. */
    override suspend fun obtenerLobby(lobbyId: String, usuarioId: String): ApiCallResult<DetalleLobbyRemoto> =
        lobbies.obtenerLobby(lobbyId, usuarioId).mapearLectura { dto ->
            dto.aDetalle(usuarioId).also {
                require(it.resumen.id == lobbyId) { "El lobby devuelto no coincide" }
            }
        }

    override suspend fun listarPorCategoria(categoriaId: String): ApiCallResult<List<ResumenLobby>> =
        lobbies.listarPorCategoria(categoriaId).mapearLectura { lista ->
            lista.map { dto ->
                requireNotNull(dto).aResumen().also {
                    require(it.categoriaId == categoriaId) { "Lobby de otra categoría en la respuesta" }
                }
            }
        }

    /** Administrativo (JOIN reducido). No usar para Explorar ni para datos privados. */
    override suspend fun listarDetalleAdministrativo(): ApiCallResult<List<ResumenLobby>> =
        lobbies.listarDetalleAdministrativo().mapearLectura { lista ->
            lista.map { requireNotNull(it).aResumen() }
        }

    override suspend fun listarPublicosActivos(): ApiCallResult<List<ResumenLobby>> =
        lobbies.listarPublicosActivos().mapearLectura { lista -> lista.map { requireNotNull(it).aResumen() } }

    override suspend fun listarMisLobbies(usuarioId: String): ApiCallResult<List<ResumenLobby>> =
        lobbies.listarMisLobbies(usuarioId).mapearLectura { lista ->
            lista.map { requireNotNull(it).aResumen(usuarioId) }
        }

    companion object {
        fun crear() = LobbyLecturasRemotas(
            CategoriasRemoteDataSource.crear(),
            LobbiesLecturaRemoteDataSource.crear(),
        )
    }
}
