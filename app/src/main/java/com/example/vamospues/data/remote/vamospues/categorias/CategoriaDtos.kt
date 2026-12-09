package com.example.vamospues.data.remote.vamospues.categorias

/**
 * Esquema `Categoria` de OpenAPI. Los campos son anulables porque Gson no garantiza
 * los requeridos; el mapper los valida antes de construir el dominio.
 */
data class CategoriaDto(
    val id: String?,
    val nombre: String?,
    val requiereVerificacionEdad: Int?,
)

/** Cuerpo de POST `crear-categoria` (esquema `CrearCategoria`). */
data class CrearCategoriaDto(
    val id: String,
    val nombre: String,
    val requiereVerificacionEdad: Int,
)

/** Cuerpo de POST `actualizar-categoria?id` (esquema `ActualizarCategoria`). */
data class ActualizarCategoriaDto(
    val nombre: String,
    val requiereVerificacionEdad: Int,
)
