package com.duoc.probadores.data.remote

import com.google.gson.annotations.SerializedName
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

/*
 * API EXTERNA (Parcial 4): Open-Meteo, un servicio público de clima que NO necesita API key.
 * Se usa para mostrar en el panel el clima de la tienda: los días de lluvia o de mucho frío/calor
 * cambian la afluencia de clientes a los probadores, y el personal puede prepararse.
 *
 * Es independiente de los microservicios propios (auth y tiendas): usa su propio Retrofit y su
 * propia URL, y si falla solo se oculta la tarjeta del clima (no afecta a probadores ni a la fila).
 *
 * Documentación: https://open-meteo.com/en/docs
 */

// ---------- DTOs: forma del JSON que devuelve Open-Meteo ----------

/** Respuesta completa. Solo nos interesa el bloque "current" (clima actual). */
data class ClimaRespuestaDto(val current: ClimaActualDto?)

/**
 * Clima actual. @SerializedName le dice a Gson cómo se llama el campo en el JSON
 * (viene en inglés y con guion bajo; en Kotlin usamos nombres en español).
 */
data class ClimaActualDto(
    @SerializedName("temperature_2m") val temperatura: Double,
    @SerializedName("precipitation") val precipitacion: Double,
    @SerializedName("weather_code") val codigoClima: Int
)

// ---------- Interfaz Retrofit ----------

interface ClimaApi {
    /**
     * GET https://api.open-meteo.com/v1/forecast?latitude=..&longitude=..&current=..&timezone=..
     * [campos] indica qué datos del clima actual queremos recibir.
     */
    @GET("v1/forecast")
    suspend fun climaActual(
        @Query("latitude") latitud: Double,
        @Query("longitude") longitud: Double,
        @Query("current") campos: String,
        @Query("timezone") zonaHoraria: String
    ): ClimaRespuestaDto
}

/** Dirección base y valores fijos de la consulta. */
object ConfigClima {
    const val URL = "https://api.open-meteo.com/"
    const val CAMPOS = "temperature_2m,precipitation,weather_code"
    const val ZONA_HORARIA = "auto"

    /** Crea el cliente Retrofit de la API del clima (se llama una sola vez, en ProbadoresApp). */
    fun crearApi(): ClimaApi {
        val cliente = OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(URL)
            .client(cliente)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(ClimaApi::class.java)
    }
}
