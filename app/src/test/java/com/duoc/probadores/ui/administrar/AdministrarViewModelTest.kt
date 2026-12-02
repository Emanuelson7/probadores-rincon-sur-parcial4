package com.duoc.probadores.ui.administrar

import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.model.EstadoServicio
import com.duoc.probadores.model.ProbadorEntity
import com.duoc.probadores.model.TiendaEntity
import com.duoc.probadores.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AdministrarViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private lateinit var repo: ProbadorRepository
    private lateinit var vm: AdministrarViewModel

    @Before
    fun setUp() {
        repo = mockk(relaxed = true)
        every { repo.observarTienda(1) } returns flowOf(TiendaEntity(1, "Jumbo Chicureo"))
        every { repo.observarProbadores(1) } returns flowOf(emptyList())
        vm = AdministrarViewModel(repo, tiendaId = 1)
    }

    @Test
    fun agregarProbadorLlamaRepositorioYMuestraMensaje() {
        vm.agregarProbador()
        coVerify { repo.agregarProbador(1) }
        assertEquals("Probador agregado", vm.mensaje)
    }

    @Test
    fun guardarEstadoExigeMotivoSiNoEsActivoYControlaProbadorOcupado() {
        val probador = ProbadorEntity(id = 5, numero = 2, ocupado = true, tiendaId = 1)
        vm.abrirEstado(probador)
        vm.elegirEstado(EstadoServicio.EN_REPARACION)
        vm.onMotivoChange("")

        vm.guardarEstado()
        assertNotNull(vm.errorMotivo)
        coVerify(exactly = 0) { repo.cambiarEstadoServicio(any(), any(), any()) }

        vm.onMotivoChange("Puerta dañada")
        coEvery { repo.cambiarEstadoServicio(5, EstadoServicio.EN_REPARACION, "Puerta dañada") } returns false
        vm.guardarEstado()

        assertEquals("Primero libera el probador 2 (está ocupado)", vm.mensaje)
        assertNull(vm.editando)
    }

    @Test
    fun confirmarEliminarEliminaProbadorLibre() {
        val probador = ProbadorEntity(id = 7, numero = 4, ocupado = false, tiendaId = 1)
        coEvery { repo.eliminarProbador(7) } returns true

        vm.pedirEliminar(probador)
        vm.confirmarEliminar()

        assertEquals("Probador 4 eliminado", vm.mensaje)
        assertNull(vm.porEliminar)
    }
}
