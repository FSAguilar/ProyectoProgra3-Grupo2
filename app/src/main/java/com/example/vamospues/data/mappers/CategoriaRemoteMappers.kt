package com.example.vamospues.data.mappers

import com.example.vamospues.data.remote.vamospues.categorias.ActualizarCategoriaDto
import com.example.vamospues.data.remote.vamospues.categorias.CategoriaDto
import com.example.vamospues.data.remote.vamospues.categorias.CrearCategoriaDto
import com.example.vamospues.model.Categoria

/**
 * Convierte una bandera entera 0/1 de la API. Cualquier otro valor, o su ausencia,
 * es un error de contrato (IllegalArgumentException).
 */
internal fun banderaRemotaABoolean(valor: Int?, campo: String): Boolean =
    when (requireNotNull(valor) { "Campo requerido ausente: $campo" }) {
        0 -> false
        1 -> true
        else -> throw IllegalArgumentException("Valor 0/1 inválido en $campo: $valor")
    }

internal fun Boolean.aBanderaRemota(): Int = if (this) 1 else 0

fun CategoriaDto.aDominio(): Categoria = Categoria(
    id = requireNotNull(id) { "Campo requerido ausente: id" },
    nombre = requireNotNull(nombre) { "Campo requerido ausente: nombre" },
    requiereVerificacionEdad = banderaRemotaABoolean(requiereVerificacionEdad, "requiereVerificacionEdad"),
)

fun Categoria.aCrearCategoriaDto(): CrearCategoriaDto = CrearCategoriaDto(
    id = id,
    nombre = nombre,
    requiereVerificacionEdad = requiereVerificacionEdad.aBanderaRemota(),
)

fun Categoria.aActualizarCategoriaDto(): ActualizarCategoriaDto = ActualizarCategoriaDto(
    nombre = nombre,
    requiereVerificacionEdad = requiereVerificacionEdad.aBanderaRemota(),
)
