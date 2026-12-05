
package com.duoc.probadores.ui.tiendas

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.duoc.probadores.model.ResumenTienda
import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.domain.Validador
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Pantalla del ADMINISTRADOR:
 * lista de tiendas, creación y eliminación.
 */
class TiendasViewModel(private val repo: ProbadorRepository) : ViewModel() {

    /** Tiendas con cantidad de probadores y fuera de servicio. */
    val tiendas: StateFlow<List<ResumenTienda>> =
        repo.observarResumenTiendas()
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                emptyList()
            )

    init {
        // Al abrir la lista se descargan las tiendas del servidor.
        viewModelScope.launch {
            repo.sincronizarTodo()
        }
    }

    // Estado del diálogo "Nueva tienda".
    var mostrarDialogo by mutableStateOf(false)
        private set

    var nombre by mutableStateOf("")
        private set

    var cantidad by mutableStateOf("")
        private set

    var errorNombre by mutableStateOf<String?>(null)
        private set

    var errorCantidad by mutableStateOf<String?>(null)
        private set

    // Estado del diálogo de confirmación de eliminación.
    var tiendaPorEliminar by mutableStateOf<ResumenTienda?>(null)
        private set

    var eliminando by mutableStateOf(false)
        private set

    // Mensaje para el Snackbar.
    var mensaje by mutableStateOf<String?>(null)
        private set

    fun abrirDialogo() {
        nombre = ""
        cantidad = ""
        errorNombre = null
        errorCantidad = null
        mostrarDialogo = true
    }

    fun cerrarDialogo() {
        mostrarDialogo = false
    }

    fun onNombreChange(v: String) {
        nombre = v
        errorNombre = Validador.nombreTienda(v)
    }

    fun onCantidadChange(v: String) {
        cantidad = v.filter { it.isDigit() }
        errorCantidad = Validador.cantidadProbadores(cantidad)
    }

    fun crear() {
        errorNombre = Validador.nombreTienda(nombre)
        errorCantidad = Validador.cantidadProbadores(cantidad)

        if (errorNombre != null || errorCantidad != null) return

        viewModelScope.launch {
            if (repo.crearTienda(nombre, cantidad.toInt())) {
                mostrarDialogo = false
                mensaje = "Tienda creada correctamente"
            } else {
                errorNombre = "Ya existe una tienda con ese nombre"
            }
        }
    }

    // Abre la confirmación antes de eliminar.
    fun solicitarEliminar(tienda: ResumenTienda) {
        tiendaPorEliminar = tienda
    }

    fun cancelarEliminar() {
        if (!eliminando) {
            tiendaPorEliminar = null
        }
    }

    // Elimina la tienda seleccionada.
    fun confirmarEliminar() {
        val tienda = tiendaPorEliminar ?: return

        viewModelScope.launch {
            eliminando = true

            try {
                val eliminado = repo.eliminarTienda(tienda.id)

                if (eliminado) {
                    mensaje = "Tienda eliminada correctamente"
                    tiendaPorEliminar = null
                } else {
                    mensaje = "No se pudo eliminar la tienda. Comprueba si tiene probadores asociados o si hay conexión con el servidor."
                }
            } catch (e: Exception) {
                mensaje = "Error al eliminar la tienda"
            } finally {
                eliminando = false
            }
        }
    }

    /**
     * El asistente guarda su tienda de trabajo.
     * El administrador puede entrar a todas las tiendas.
     */
    fun elegirTienda(
        tiendaId: Int,
        usuarioId: Int,
        esAdmin: Boolean,
        alTerminar: () -> Unit
    ) {
        viewModelScope.launch {
            if (!esAdmin) {
                repo.guardarTiendaDeTrabajo(usuarioId, tiendaId)
            }
            alTerminar()
        }
    }

    fun limpiarMensaje() {
        mensaje = null
    }
}