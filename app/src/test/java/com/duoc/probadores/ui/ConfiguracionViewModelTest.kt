package com.duoc.probadores.ui

import com.duoc.probadores.MainDispatcherRule
import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.model.ConfiguracionEntity
import com.duoc.probadores.ui.configuracion.ConfiguracionViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ConfiguracionViewModelTest {

    @get:Rule val reglaMain = MainDispatcherRule()

    private val repo = mockk<ProbadorRepository>().also {
        coEvery { it.observarConfiguracion(2) } returns flowOf(ConfiguracionEntity(id = 2, tiempoLimiteMin = 20))
        coEvery { it.guardarTiempoLimite(any(), any()) } returns Unit
    }
    private lateinit var vm: ConfiguracionViewModel

    // Se crea en @Before (no al declarar el campo): así la regla ya cambió Dispatchers.Main
    // y el init del ViewModel puede lanzar corrutinas sin fallar.
    @Before fun crearViewModel() {
        vm = ConfiguracionViewModel(repo, tiendaId = 2)
    }

    @Test fun cargaElTiempoLimiteGuardadoDeLaTienda() {
        assertEquals("20", vm.tiempo)
    }

    @Test fun ignoraLetrasYValidaElRango() {
        vm.onTiempoChange("1a5")
        assertEquals("15", vm.tiempo)
        assertNull(vm.error)
        vm.onTiempoChange("500")
        assertNotNull(vm.error)
        vm.onTiempoChange("")
        assertNotNull(vm.error)
    }

    @Test fun guardarValorValidoLlamaAlRepositorio() = runTest {
        vm.onTiempoChange("25")
        vm.guardar()
        coVerify { repo.guardarTiempoLimite(2, 25) }
        assertTrue(vm.guardado)
    }

    @Test fun guardarValorInvalidoNoLlamaAlRepositorio() = runTest {
        vm.onTiempoChange("0")
        vm.guardar()
        assertNotNull(vm.error)
        assertFalse(vm.guardado)
        coVerify(exactly = 0) { repo.guardarTiempoLimite(any(), any()) }
    }

    @Test fun editarDespuesDeGuardarQuitaLaMarcaDeGuardado() = runTest {
        vm.onTiempoChange("25"); vm.guardar()
        vm.onTiempoChange("30")
        assertFalse(vm.guardado)
    }
}
