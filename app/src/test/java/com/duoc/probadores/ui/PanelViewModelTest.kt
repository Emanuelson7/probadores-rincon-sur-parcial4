package com.duoc.probadores.ui

import com.duoc.probadores.MainDispatcherRule
import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.model.ConfiguracionEntity
import com.duoc.probadores.model.FilaEntity
import com.duoc.probadores.model.ProbadorEntity
import com.duoc.probadores.model.TiendaEntity
import com.duoc.probadores.ui.panel.PanelViewModel
import com.duoc.probadores.util.Notificador
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class PanelViewModelTest {

    @get:Rule val reglaMain = MainDispatcherRule()

    private val libre = ProbadorEntity(id = 1, numero = 1, tiendaId = 1)
    // Ocupado desde 1970: para el reloj real ya superó el límite -> uso prolongado.
    private val prolongado = ProbadorEntity(id = 2, numero = 2, ocupado = true, horaInicio = 0L, tiendaId = 1)
    private val enReparacion = ProbadorEntity(id = 3, numero = 3, tiendaId = 1, estadoServicio = "EN_REPARACION", motivoServicio = "Puerta dañada")

    private val repo = mockk<ProbadorRepository>().also {
        coEvery { it.observarProbadores(1) } returns flowOf(listOf(libre, prolongado, enReparacion))
        coEvery { it.observarConfiguracion(1) } returns flowOf(ConfiguracionEntity(id = 1, tiempoLimiteMin = 15))
        coEvery { it.observarFila(1) } returns flowOf(FilaEntity(id = 1, clientesEsperando = 3))
        coEvery { it.observarTienda(1) } returns flowOf(TiendaEntity(1, "Jumbo Chicureo"))
        coEvery { it.sincronizarTienda(1) } returns true
        coEvery { it.marcarAlertado(any()) } returns Unit
        coEvery { it.cambiarFila(any(), any()) } returns Unit
    }
    private val notificador = mockk<Notificador>(relaxed = true)
    private lateinit var vm: PanelViewModel

    @Before fun crearViewModel() {
        vm = PanelViewModel(repo, notificador, tiendaId = 1)
    }

    @Test fun resumeLosProbadoresDeLaTienda() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.estado.collect { } }
        val e = vm.estado.value
        assertEquals("Jumbo Chicureo", e.nombreTienda)
        assertEquals(3, e.probadores.size)
        assertEquals(1, e.libres)
        assertEquals(1, e.ocupados)
        assertEquals(1, e.fueraServicio)
        assertEquals(3, e.clientesEsperando)
    }

    @Test fun alIniciarSincronizaConElServidor() = runTest {
        coVerify { repo.sincronizarTienda(1) }
    }

    @Test fun avisaUnaSolaVezDelUsoProlongado() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.estado.collect { } }
        verify(exactly = 1) { notificador.alertarUsoProlongado(2, any()) }
        coVerify(exactly = 1) { repo.marcarAlertado(2) }
    }

    @Test fun sumarYRestarFilaLlamanAlRepositorio() = runTest {
        vm.sumarFila()
        coVerify { repo.cambiarFila(1, 1) }
        vm.restarFila()
        coVerify { repo.cambiarFila(1, -1) }
    }
}
