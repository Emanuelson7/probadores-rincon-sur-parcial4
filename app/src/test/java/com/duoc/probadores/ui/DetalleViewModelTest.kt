package com.duoc.probadores.ui

import com.duoc.probadores.MainDispatcherRule
import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.domain.EstadoProbador
import com.duoc.probadores.model.ConfiguracionEntity
import com.duoc.probadores.model.ProbadorEntity
import com.duoc.probadores.ui.detalle.DetalleViewModel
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
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class DetalleViewModelTest {

    @get:Rule val reglaMain = MainDispatcherRule()

    // horaInicio = 0 (año 1970): para el reloj real el probador lleva "muchísimo" tiempo ocupado -> PROLONGADO.
    private val probador = ProbadorEntity(id = 5, numero = 2, ocupado = true, horaInicio = 0L, nota = "nota vieja", tiendaId = 1)
    private val repo = mockk<ProbadorRepository>().also {
        coEvery { it.observarProbador(5) } returns flowOf(probador)
        coEvery { it.observarConfiguracion(1) } returns flowOf(ConfiguracionEntity(id = 1, tiempoLimiteMin = 15))
        coEvery { it.ocupar(any()) } returns Unit
        coEvery { it.liberar(any()) } returns Unit
        coEvery { it.guardarNota(any(), any()) } returns Unit
        coEvery { it.guardarFoto(any(), any()) } returns Unit
    }
    private lateinit var vm: DetalleViewModel

    @Before fun crearViewModel() {
        vm = DetalleViewModel(repo, id = 5, tiendaId = 1)
    }

    @Test fun cargaLaNotaGuardada() {
        assertEquals("nota vieja", vm.nota)
    }

    @Test fun calculaElEstadoDelProbador() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect { } }
        assertEquals(EstadoProbador.PROLONGADO, vm.uiState.value.estado)
        assertEquals(5, vm.uiState.value.probador?.id)
    }

    @Test fun ocuparYLiberarLlamanAlRepositorio() = runTest {
        vm.ocupar()
        coVerify { repo.ocupar(5) }
        vm.liberar()
        coVerify { repo.liberar(5) }
        assertEquals("", vm.nota)            // al liberar se limpia el reporte
        assertNull(vm.errorNota)
    }

    @Test fun notaCortaMuestraError() {
        vm.onNotaChange("ab")
        assertNotNull(vm.errorNota)
        vm.onNotaChange("Prenda olvidada")
        assertNull(vm.errorNota)
    }

    @Test fun reporteInvalidoNoSeGuarda() = runTest {
        vm.onNotaChange("")
        vm.guardarReporte()
        assertNotNull(vm.errorNota)
        coVerify(exactly = 0) { repo.guardarNota(any(), any()) }
    }

    @Test fun reporteValidoSeGuardaSinEspaciosSobrantes() = runTest {
        vm.onNotaChange("  Prenda olvidada  ")
        vm.guardarReporte()
        coVerify { repo.guardarNota(5, "Prenda olvidada") }
        assertEquals("Reporte guardado", vm.mensaje)
        vm.limpiarMensaje()
        assertNull(vm.mensaje)
    }

    @Test fun guardaLaFotoYAvisa() = runTest {
        vm.guardarFoto("/fotos/p5.jpg")
        coVerify { repo.guardarFoto(5, "/fotos/p5.jpg") }
        assertEquals("Foto guardada", vm.mensaje)
    }

    @Test fun avisaSiSeDeniegaElPermisoDeCamara() {
        vm.avisarPermisoDenegado()
        assertNotNull(vm.mensaje)
    }
}
