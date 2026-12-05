
package com.duoc.probadores.ui.administrar

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.domain.Validador
import com.duoc.probadores.model.EstadoServicio
import com.duoc.probadores.model.ProbadorEntity
import com.duoc.probadores.model.TiendaEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AdministrarViewModel(
    private val repo: ProbadorRepository,
    private val tiendaId: Int
) : ViewModel() {

    val tienda: StateFlow<TiendaEntity?> =
        repo.observarTienda(tiendaId).stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            null
        )

    val probadores: StateFlow<List<ProbadorEntity>> =
        repo.observarProbadores(tiendaId).stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList()
        )

    // ---------------- MODIFICAR NOMBRE DE TIENDA ----------------

    var editandoNombre by mutableStateOf(false)
        private set

    var nombreTienda by mutableStateOf("")
        private set

    var errorNombre by mutableStateOf<String?>(null)
        private set

    var guardandoNombre by mutableStateOf(false)
        private set

    // Abrir ventana para editar el nombre.
    fun abrirEditarNombre() {
        nombreTienda = tienda.value?.nombre ?: ""
        errorNombre = null
        editandoNombre = true
    }

    // Cambiar el texto del nombre.
    fun onNombreTiendaChange(valor: String) {
        nombreTienda = valor
        errorNombre = if (valor.isBlank()) {
            "El nombre de la tienda es obligatorio"
        } else {
            null
        }
    }

    // Cerrar ventana de edición.
    fun cerrarEditarNombre() {
        editandoNombre = false
        errorNombre = null
    }

    // Guardar el nuevo nombre.
    fun guardarNombreTienda() {
        val nombre = nombreTienda.trim()

        if (nombre.isBlank()) {
            errorNombre = "El nombre de la tienda es obligatorio"
            return
        }

        if (guardandoNombre) return

        viewModelScope.launch {
            guardandoNombre = true

            try {
                val ok = repo.actualizarTienda(tiendaId, nombre)

                mensaje = if (ok) {
                    editandoNombre = false
                    "Nombre de la tienda actualizado correctamente"
                } else {
                    "No se pudo modificar el nombre. Comprueba que no esté repetido y que haya conexión."
                }
            } catch (e: Exception) {
                mensaje = "Error al modificar el nombre de la tienda"
            } finally {
                guardandoNombre = false
            }
        }
    }

    // ---------------- DIÁLOGO CAMBIAR ESTADO ----------------

    var editando by mutableStateOf<ProbadorEntity?>(null)
        private set

    var estadoElegido by mutableStateOf(EstadoServicio.ACTIVO)
        private set

    var motivo by mutableStateOf("")
        private set

    var errorMotivo by mutableStateOf<String?>(null)
        private set

    // ---------------- DIÁLOGO ELIMINAR ----------------

    var porEliminar by mutableStateOf<ProbadorEntity?>(null)
        private set

    // ---------------- MENSAJE ----------------

    var mensaje by mutableStateOf<String?>(null)
        private set

    // Agregar probador.
    fun agregarProbador() {
        viewModelScope.launch {
            repo.agregarProbador(tiendaId)
            mensaje = "Probador agregado"
        }
    }

    // Abrir edición de estado.
    fun abrirEstado(p: ProbadorEntity) {
        editando = p
        estadoElegido = EstadoServicio.desde(p.estadoServicio)
        motivo = p.motivoServicio
        errorMotivo = null
    }

    fun cerrarEstado() {
        editando = null
    }

    fun elegirEstado(e: EstadoServicio) {
        estadoElegido = e
        errorMotivo = null
    }

    fun onMotivoChange(v: String) {
        motivo = v
        errorMotivo = Validador.motivoServicio(v)
    }

    // Guardar estado del probador.
    fun guardarEstado() {
        val p = editando ?: return

        if (estadoElegido != EstadoServicio.ACTIVO) {
            errorMotivo = Validador.motivoServicio(motivo)
            if (errorMotivo != null) return
        }

        viewModelScope.launch {
            val motivoFinal =
                if (estadoElegido == EstadoServicio.ACTIVO) {
                    ""
                } else {
                    motivo.trim()
                }

            val ok = repo.cambiarEstadoServicio(
                p.id,
                estadoElegido,
                motivoFinal
            )

            mensaje = if (ok) {
                "Probador ${p.numero}: ${estadoElegido.etiqueta}"
            } else {
                "Primero libera el probador ${p.numero} (está ocupado)"
            }

            editando = null
        }
    }

    // ---------------- ELIMINAR PROBADOR ----------------

    fun pedirEliminar(p: ProbadorEntity) {
        porEliminar = p
    }

    fun cancelarEliminar() {
        porEliminar = null
    }

    fun confirmarEliminar() {
        val p = porEliminar ?: return

        viewModelScope.launch {
            mensaje = if (repo.eliminarProbador(p.id)) {
                "Probador ${p.numero} eliminado"
            } else {
                "No se puede eliminar un probador ocupado"
            }

            porEliminar = null
        }
    }

    fun limpiarMensaje() {
        mensaje = null
    }
}
