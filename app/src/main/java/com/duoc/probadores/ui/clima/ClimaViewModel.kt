package com.duoc.probadores.ui.clima

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.duoc.probadores.data.repository.ClimaRepository
import com.duoc.probadores.domain.Clima
import kotlinx.coroutines.launch

/** ViewModel de la tarjeta de clima del panel (consume la API externa Open-Meteo). */
class ClimaViewModel(private val repo: ClimaRepository) : ViewModel() {

    /** Los tres estados posibles de la tarjeta. */
    sealed interface EstadoClima {
        data object Cargando : EstadoClima
        data class Listo(val clima: Clima) : EstadoClima
        data class Error(val mensaje: String) : EstadoClima
    }

    var estado by mutableStateOf<EstadoClima>(EstadoClima.Cargando)
        private set

    /** Consulta el clima de la tienda. Se llama al abrir el panel y desde el botón "Actualizar". */
    fun cargar(nombreTienda: String) {
        viewModelScope.launch {
            estado = EstadoClima.Cargando
            repo.climaDeTienda(nombreTienda)
                .onSuccess { estado = EstadoClima.Listo(it) }
                .onFailure { estado = EstadoClima.Error("No se pudo obtener el clima. Revisa tu conexión.") }
        }
    }
}
