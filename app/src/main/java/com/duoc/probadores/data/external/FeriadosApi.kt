package com.duoc.probadores.data.external

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import java.time.LocalDate

/** Datos entregados por la API pública Nager.Date. */
data class FeriadoDto(
    val date: String,
    val localName: String,
    val name: String
)

interface FeriadosApi {
    @GET("api/v3/PublicHolidays/{year}/CL")
    suspend fun feriadosChile(@Path("year") year: Int): List<FeriadoDto>

    companion object {
        fun crear(): FeriadosApi = Retrofit.Builder()
            .baseUrl("https://date.nager.at/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FeriadosApi::class.java)
    }
    
}

/** Selecciona el próximo feriado, incluyendo hoy si coincide con la fecha actual. */
fun proximoFeriado(feriados: List<FeriadoDto>, hoy: LocalDate): FeriadoDto? =
    feriados.mapNotNull { feriado ->
        runCatching { LocalDate.parse(feriado.date) to feriado }.getOrNull()
    }.filter { (fecha, _) -> !fecha.isBefore(hoy) }
        .minByOrNull { (fecha, _) -> fecha }
        ?.second
