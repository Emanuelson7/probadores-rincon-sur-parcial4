package com.duoc.probadores.ui

import com.duoc.probadores.MainDispatcherRule
import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.model.EstadoServicio
import com.duoc.probadores.model.ProbadorEntity
import com.duoc.probadores.model.TiendaEntity
import com.duoc.probadores.ui.administrar.AdministrarViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class AdministrarViewModelTest {

    @get:Rule val reglaMain = MainDispatcherRule()

    private val probador = ProbadorEntity(id = 10, numero = 3, tiendaId = 1)
    private val repo = mockk<ProbadorRepository>().also {
        coEvery { it.observarTienda(1) } returns flowOf(TiendaEntity(1, "Jumbo Chicureo"))
        coEvery { it.observarProbadores(1) } returns flowOf(listOf(probador))
    }
    private lateinit var vm: AdministrarViewModel

    // Se crea en @Before (no al declarar el campo): así la regla ya cambió Dispatchers.Main
    // y el init del ViewModel puede lanzar corrutinas sin fallar.
    @Before fun crearViewModel() {
        vm = AdministrarViewModel(repo, tiendaId = 1)
    }

    @Test fun exponeLaTiendaYSusProbadores() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.tienda.collect { } }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.probadores.collect { } }
        assertEquals("Jumbo Chicureo", vm.tienda.value?.nombre)
        assertEquals(1, vm.probadores.value.size)
    }

    @Test fun agregarProbadorLlamaAlRepositorioYAvisa() = runTest {
        coEvery { repo.agregarProbador(1) } returns Unit
        vm.agregarProbador()
        coVerify { repo.agregarProbador(1) }
        assertEquals("Probador agregado", vm.mensaje)
        vm.limpiarMensaje()
        assertNull(vm.mensaje)
    }

    @Test fun abrirEstadoCargaLosDatosDelProbador() {
        vm.abrirEstado(probador.copy(estadoServicio = "EN_REPARACION", motivoServicio = "Puerta dañada"))
        assertNotNull(vm.editando)
        assertEquals(EstadoServicio.EN_REPARACION, vm.estadoElegido)
        assertEquals("Puerta dañada", vm.motivo)
        vm.cerrarEstado()
        assertNull(vm.editando)
    }

    @Test fun fueraDeServicioExigeMotivo() = runTest {
        vm.abrirEstado(probador)
        vm.elegirEstado(EstadoServicio.EN_REPARACION)
        vm.guardarEstado()
        assertNotNull(vm.errorMotivo)
        coVerify(exactly = 0) { repo.cambiarEstadoServicio(any(), any(), any()) }
    }

    @Test fun guardaElEstadoFueraDeServicioConMotivo() = runTest {
        coEvery { repo.cambiarEstadoServicio(10, EstadoServicio.EN_REPARACION, "Puerta dañada") } returns true
        vm.abrirEstado(probador)
        vm.elegirEstado(EstadoServicio.EN_REPARACION)
        vm.onMotivoChange("Puerta dañada")
        vm.guardarEstado()
        assertEquals("Probador 3: En reparación", vm.mensaje)
        assertNull(vm.editando)
    }

    @Test fun volverAOperativoEnviaMotivoVacio() = runTest {
        coEvery { repo.cambiarEstadoServicio(10, EstadoServicio.ACTIVO, "") } returns true
        vm.abrirEstado(probador.copy(estadoServicio = "NO_DISPONIBLE", motivoServicio = "Espejo roto"))
        vm.elegirEstado(EstadoServicio.ACTIVO)
        vm.guardarEstado()
        coVerify { repo.cambiarEstadoServicio(10, EstadoServicio.ACTIVO, "") }
    }

    @Test fun probadorOcupadoNoSePuedeDejarFueraDeServicio() = runTest {
        coEvery { repo.cambiarEstadoServicio(any(), any(), any()) } returns false
        vm.abrirEstado(probador)
        vm.elegirEstado(EstadoServicio.NO_DISPONIBLE)
        vm.onMotivoChange("Espejo roto")
        vm.guardarEstado()
        assertTrue(vm.mensaje!!.contains("Primero libera"))
    }

    @Test fun guardarSinProbadorEnEdicionNoHaceNada() = runTest {
        vm.guardarEstado()
        coVerify(exactly = 0) { repo.cambiarEstadoServicio(any(), any(), any()) }
    }

    @Test fun eliminarConConfirmacion() = runTest {
        coEvery { repo.eliminarProbador(10) } returns true
        vm.pedirEliminar(probador)
        assertNotNull(vm.porEliminar)
        vm.confirmarEliminar()
        assertEquals("Probador 3 eliminado", vm.mensaje)
        assertNull(vm.porEliminar)
    }

    @Test fun noSePuedeEliminarUnProbadorOcupado() = runTest {
        coEvery { repo.eliminarProbador(10) } returns false
        vm.pedirEliminar(probador)
        vm.confirmarEliminar()
        assertEquals("No se puede eliminar un probador ocupado", vm.mensaje)
    }

    @Test fun cancelarEliminarNoLlamaAlRepositorio() = runTest {
        vm.pedirEliminar(probador)
        vm.cancelarEliminar()
        assertNull(vm.porEliminar)
        vm.confirmarEliminar()
        coVerify(exactly = 0) { repo.eliminarProbador(any()) }
    }
}
