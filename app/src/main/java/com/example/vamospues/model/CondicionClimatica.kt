package com.example.vamospues.model

/** Familia visual de una condición; la UI elige el icono a partir de ella. */
enum class GrupoClima { DESPEJADO, NUBES, NIEBLA, LLOVIZNA, LLUVIA, NIEVE, TORMENTA }

/**
 * Interpretación de los códigos meteorológicos WMO 4677 que usa Open-Meteo en `weather_code`.
 *
 * Open-Meteo solo emite este subconjunto (documentación "WMO Weather interpretation codes").
 * Un código fuera de la tabla no se adivina: [desdeCodigo] devuelve `null`.
 */
enum class CondicionClimatica(val codigoWmo: Int, val descripcion: String, val grupo: GrupoClima) {
    DESPEJADO(0, "Despejado", GrupoClima.DESPEJADO),
    MAYORMENTE_DESPEJADO(1, "Mayormente despejado", GrupoClima.DESPEJADO),
    PARCIALMENTE_NUBLADO(2, "Parcialmente nublado", GrupoClima.NUBES),
    NUBLADO(3, "Nublado", GrupoClima.NUBES),
    NIEBLA(45, "Niebla", GrupoClima.NIEBLA),
    NIEBLA_CON_ESCARCHA(48, "Niebla con escarcha", GrupoClima.NIEBLA),
    LLOVIZNA_LIGERA(51, "Llovizna ligera", GrupoClima.LLOVIZNA),
    LLOVIZNA_MODERADA(53, "Llovizna moderada", GrupoClima.LLOVIZNA),
    LLOVIZNA_DENSA(55, "Llovizna densa", GrupoClima.LLOVIZNA),
    LLOVIZNA_HELADA_LIGERA(56, "Llovizna helada ligera", GrupoClima.LLOVIZNA),
    LLOVIZNA_HELADA_DENSA(57, "Llovizna helada densa", GrupoClima.LLOVIZNA),
    LLUVIA_LIGERA(61, "Lluvia ligera", GrupoClima.LLUVIA),
    LLUVIA_MODERADA(63, "Lluvia moderada", GrupoClima.LLUVIA),
    LLUVIA_FUERTE(65, "Lluvia fuerte", GrupoClima.LLUVIA),
    LLUVIA_HELADA_LIGERA(66, "Lluvia helada ligera", GrupoClima.LLUVIA),
    LLUVIA_HELADA_FUERTE(67, "Lluvia helada fuerte", GrupoClima.LLUVIA),
    NEVADA_LIGERA(71, "Nevada ligera", GrupoClima.NIEVE),
    NEVADA_MODERADA(73, "Nevada moderada", GrupoClima.NIEVE),
    NEVADA_FUERTE(75, "Nevada fuerte", GrupoClima.NIEVE),
    GRANOS_DE_NIEVE(77, "Granos de nieve", GrupoClima.NIEVE),
    CHUBASCOS_LIGEROS(80, "Chubascos ligeros", GrupoClima.LLUVIA),
    CHUBASCOS_MODERADOS(81, "Chubascos moderados", GrupoClima.LLUVIA),
    CHUBASCOS_VIOLENTOS(82, "Chubascos violentos", GrupoClima.LLUVIA),
    CHUBASCOS_DE_NIEVE_LIGEROS(85, "Chubascos de nieve ligeros", GrupoClima.NIEVE),
    CHUBASCOS_DE_NIEVE_FUERTES(86, "Chubascos de nieve fuertes", GrupoClima.NIEVE),
    TORMENTA(95, "Tormenta eléctrica", GrupoClima.TORMENTA),
    TORMENTA_CON_GRANIZO_LEVE(96, "Tormenta con granizo leve", GrupoClima.TORMENTA),
    TORMENTA_CON_GRANIZO_FUERTE(99, "Tormenta con granizo fuerte", GrupoClima.TORMENTA),
    ;

    companion object {
        private val porCodigo = entries.associateBy(CondicionClimatica::codigoWmo)

        fun desdeCodigo(codigo: Int?): CondicionClimatica? = codigo?.let(porCodigo::get)
    }
}
