package com.duoc.probadores.data.repository

import com.duoc.probadores.data.remote.ClimaApi
import com.duoc.probadores.data.remote.ConfigClima
import com.duoc.probadores.domain.Clima
import com.duoc.probadores.domain.ReglasClima
import com.duoc.probadores.domain.UbicacionesTienda
import kotlinx.coroutines.CancellationException

/**
 * Repositorio de la API EXTERNA del clima. Está separado de [ProbadorRepository] a propósito:
 * así el clima nunca interfiere con los datos locales (Room) ni con los microservicios propios.
 */
interface ClimaRepository {
    /** Clima actual en la ubicación de la tienda. Result.failure si no hay conexión o la API falla. */
    suspend fun climaDeTienda(nombreTienda: String): Result<Clima>
}

class ClimaRepositoryImpl(private val api: ClimaApi) : ClimaRepository {

    override suspend fun climaDeTienda(nombreTienda: String): Result<Clima> {
        return try {
            val lugar = UbicacionesTienda.coordenadas(nombreTienda)
            val respuesta = api.climaActual(lugar.latitud, lugar.longitud, ConfigClima.CAMPOS, ConfigClima.ZONA_HORARIA)
            val actual = respuesta.current
                ?: return Result.failure(IllegalStateException("La API no devolvió el clima actual"))
            Result.success(ReglasClima.construir(actual.temperatura, actual.precipitacion, actual.codigoClima))
        } catch (e: CancellationException) {
            throw e                          // nunca se traga la cancelación de corrutinas
        } catch (e: Exception) {
            Result.failure(e)                // sin red, tiempo agotado, JSON inválido...
        }
    }
}
