package com.duoc.probadores.domain

/**
 * Clima ya "traducido" para la pantalla (la UI no conoce el JSON de Open-Meteo).
 * [hayLluvia] y [recomendacion] las calcula [ReglasClima].
 */
data class Clima(
    val temperatura: Double,
    val precipitacion: Double,
    val descripcion: String,
    val hayLluvia: Boolean,
    val recomendacion: String
)

/** Coordenadas geográficas (grados) de una tienda. */
data class Coordenadas(val latitud: Double, val longitud: Double)

/**
 * REGLAS DE NEGOCIO del clima (funciones puras, fáciles de probar con tests unitarios).
 */
object ReglasClima {

    /** Códigos "WMO" que usa Open-Meteo -> texto en español. */
    fun descripcion(codigo: Int): String = when (codigo) {
        0 -> "Despejado"
        1, 2 -> "Parcialmente nublado"
        3 -> "Nublado"
        45, 48 -> "Neblina"
        in 51..57 -> "Llovizna"
        in 61..67 -> "Lluvia"
        in 71..77 -> "Nieve"
        in 80..82 -> "Chubascos"
        85, 86 -> "Nevazón"
        in 95..99 -> "Tormenta"
        else -> "Sin datos"
    }

    /** Hay lluvia si Open-Meteo reporta precipitación o si el código es de lluvia/chubasco/tormenta. */
    fun hayLluvia(codigo: Int, precipitacion: Double): Boolean =
        precipitacion > 0.0 || codigo in 51..67 || codigo in 80..82 || codigo in 95..99

    /**
     * Consejo para el personal según el clima. Es una REGLA DE NEGOCIO simple (heurística del equipo):
     * lluvia, frío o calor extremos cambian qué prendas se prueban y cuánta gente entra a la tienda.
     */
    fun recomendacion(temperatura: Double, lluvia: Boolean): String = when {
        lluvia -> "Día de lluvia: suele haber más clientes dentro de la tienda. Prepara más fila de espera."
        temperatura >= 28.0 -> "Hace calor: más pruebas de ropa ligera. Revisa que los probadores estén ventilados."
        temperatura <= 10.0 -> "Hace frío: más pruebas de abrigos y chaquetas. Los clientes ocuparán más tiempo cada probador."
        else -> "Clima agradable: afluencia habitual a los probadores."
    }

    /** Arma el [Clima] de la pantalla a partir de los datos crudos de la API. */
    fun construir(temperatura: Double, precipitacion: Double, codigo: Int): Clima {
        val lluvia = hayLluvia(codigo, precipitacion)
        return Clima(
            temperatura = temperatura,
            precipitacion = precipitacion,
            descripcion = descripcion(codigo),
            hayLluvia = lluvia,
            recomendacion = recomendacion(temperatura, lluvia)
        )
    }
}

/**
 * Ubicación aproximada de cada tienda para consultar su clima. Las tiendas que crea el administrador
 * no tienen coordenadas guardadas (el backend no las maneja en este MVP), así que usan Santiago centro.
 */
object UbicacionesTienda {
    private val SANTIAGO = Coordenadas(-33.4489, -70.6693)

    fun coordenadas(nombreTienda: String): Coordenadas {
        val nombre = nombreTienda.lowercase()
        return when {
            "chicureo" in nombre -> Coordenadas(-33.2833, -70.6667)
            "costanera" in nombre -> Coordenadas(-33.4172, -70.6064)
            "chamisero" in nombre -> Coordenadas(-33.2750, -70.6800)
            else -> SANTIAGO
        }
    }
}
