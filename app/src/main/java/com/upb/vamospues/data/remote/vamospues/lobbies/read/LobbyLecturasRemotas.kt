package com.upb.vamospues.data.remote.vamospues.lobbies.read

import com.upb.vamospues.data.lobbies.LobbyLecturas
import com.upb.vamospues.data.mappers.aDetalle
import com.upb.vamospues.data.mappers.aDominio
import com.upb.vamospues.data.mappers.aResumen
import com.upb.vamospues.data.remote.vamospues.categorias.CategoriasRemoteDataSource
import com.upb.vamospues.data.remote.vamospues.common.ApiCallResult
import com.upb.vamospues.model.Categoria
import com.upb.vamospues.model.DetalleLobbyRemoto
import com.upb.vamospues.model.ResumenLobby
import com.upb.vamospues.model.UsuarioAutenticado

/**
 * Implementación remota de [LobbyLecturas] (P-09B.1). Solo lee: no conoce sesión, cachés ni
 * comandos. El actor se recibe como parámetro y el servidor decide la visibilidad.
 * Un elemento inválido invalida la respuesta completa como error de contrato.
 */
class LobbyLecturasRemotas(
    private val categorias: CategoriasRemoteDataSource,
    private val lobbies: LobbiesLecturaRemoteDataSource,
) : LobbyLecturas {

    override suspend fun listarCategorias(): ApiCallResult<List<Categoria>> = listarCategorias(null)

    suspend fun listarCategorias(identidad: UsuarioAutenticado?): ApiCallResult<List<Categoria>> =
        categorias.listar(identidad).mapearLectura { lista -> lista.map { requireNotNull(it).aDominio() } }

    override suspend fun obtenerCategoria(categoriaId: String): ApiCallResult<Categoria> = obtenerCategoria(categoriaId, null)

    suspend fun obtenerCategoria(categoriaId: String, identidad: UsuarioAutenticado?): ApiCallResult<Categoria> =
        categorias.obtener(categoriaId, identidad).mapearLectura { dto ->
            dto.aDominio().also { require(it.id == categoriaId) { "La categoría devuelta no coincide" } }
        }

    /** Administrativo: incluye pendientes. No usar para Explorar. */
    override suspend fun listarLobbies(): ApiCallResult<List<ResumenLobby>> =
        lobbies.listarLobbies().mapearLectura { lista -> lista.map { requireNotNull(it).aResumen() } }

    /** 404 `LOBBY_NOT_FOUND` se conserva como Failure; ver [esLobbyNoEncontrado] y [aResultadoDetalle]. */
    override suspend fun obtenerLobby(lobbyId: String, usuarioId: String): ApiCallResult<DetalleLobbyRemoto> = obtenerLobby(lobbyId, usuarioId, null)

    suspend fun obtenerLobby(lobbyId: String, usuarioId: String, identidad: UsuarioAutenticado?): ApiCallResult<DetalleLobbyRemoto> =
        lobbies.obtenerLobby(lobbyId, usuarioId, identidad).mapearLectura { dto ->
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

    override suspend fun listarPublicosActivos(): ApiCallResult<List<ResumenLobby>> = listarPublicosActivos(null)

    suspend fun listarPublicosActivos(identidad: UsuarioAutenticado?): ApiCallResult<List<ResumenLobby>> =
        lobbies.listarPublicosActivos(identidad).mapearLectura { lista -> lista.map { requireNotNull(it).aResumen() } }

    override suspend fun listarMisLobbies(usuarioId: String): ApiCallResult<List<ResumenLobby>> = listarMisLobbies(usuarioId, null)

    suspend fun listarMisLobbies(usuarioId: String, identidad: UsuarioAutenticado?): ApiCallResult<List<ResumenLobby>> =
        lobbies.listarMisLobbies(usuarioId, identidad).mapearLectura { lista ->
            lista.map { requireNotNull(it).aResumen(usuarioId) }
        }

    companion object {
        fun crear(
            proveedorToken: com.upb.vamospues.data.auth.ProveedorIdToken? = null,
            retrofit: retrofit2.Retrofit = com.upb.vamospues.data.remote.RetrofitClient.crearVamosPuesSinAuth(),
        ) = LobbyLecturasRemotas(
            CategoriasRemoteDataSource.crear(proveedorToken, retrofit),
            LobbiesLecturaRemoteDataSource.crear(proveedorToken, retrofit),
        )
    }
}
