package com.duoc.probadores.ui

import com.duoc.probadores.MainDispatcherRule
import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.model.ResumenTienda
import com.duoc.probadores.ui.tiendas.TiendasViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class TiendasViewModelTest {

    @get:Rule val reglaMain = MainDispatcherRule()

    private val repo = mockk<ProbadorRepository>().also {
        coEvery { it.observarResumenTiendas() } returns flowOf(listOf(ResumenTienda(1, "Jumbo Chicureo", 8, 0)))
        coEvery { it.sincronizarTodo() } returns true
    }
    private lateinit var vm: TiendasViewModel

    // Se crea en @Before (no al declarar el campo): así la regla ya cambió Dispatchers.Main
    // y el init del ViewModel puede lanzar corrutinas sin fallar.
    @Before fun crearViewModel() {
        vm = TiendasViewModel(repo)
    }

    @Test fun alAbrirDescargaLasTiendasDelServidor() = runTest {
        coVerify { repo.sincronizarTodo() }
    }

    @Test fun exponeElResumenDeTiendas() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.tiendas.collect { } }
        assertEquals(1, vm.tiendas.value.size)
        assertEquals("Jumbo Chicureo", vm.tiendas.value.first().nombre)
    }

    @Test fun abrirDialogoLimpiaElFormulario() {
        vm.onNombreChange("x")
        vm.abrirDialogo()
        assertTrue(vm.mostrarDialogo)
        assertEquals("", vm.nombre)
        assertNull(vm.errorNombre)
        vm.cerrarDialogo()
        assertFalse(vm.mostrarDialogo)
    }

    @Test fun cantidadSoloAceptaNumerosYSeValida() {
        vm.onCantidadChange("1a2")
        assertEquals("12", vm.cantidad)
        assertNull(vm.errorCantidad)
        vm.onCantidadChange("99")
        assertNotNull(vm.errorCantidad)
    }

    @Test fun nombreCortoMuestraError() {
        vm.onNombreChange("ab")
        assertNotNull(vm.errorNombre)
    }

    @Test fun crearConDatosInvalidosNoLlamaAlRepositorio() = runTest {
        vm.crear()
        assertNotNull(vm.errorNombre)
        assertNotNull(vm.errorCantidad)
        coVerify(exactly = 0) { repo.crearTienda(any(), any()) }
    }

    @Test fun crearTiendaValidaCierraElDialogoYAvisa() = runTest {
        coEvery { repo.crearTienda("Jumbo Nueva", 5) } returns true
        vm.abrirDialogo()
        vm.onNombreChange("Jumbo Nueva"); vm.onCantidadChange("5")
        vm.crear()
        assertFalse(vm.mostrarDialogo)
        assertEquals("Tienda creada", vm.mensaje)
        vm.limpiarMensaje()
        assertNull(vm.mensaje)
    }

    @Test fun tiendaRepetidaMuestraErrorEnElNombre() = runTest {
        coEvery { repo.crearTienda(any(), any()) } returns false
        vm.onNombreChange("Jumbo Chicureo"); vm.onCantidadChange("5")
        vm.crear()
        assertEquals("Ya existe una tienda con ese nombre", vm.errorNombre)
    }

    @Test fun asistenteRecuerdaSuTiendaAlElegir() = runTest {
        coEvery { repo.guardarTiendaDeTrabajo(any(), any()) } returns Unit
        var termino = false
        vm.elegirTienda(tiendaId = 3, usuarioId = 9, esAdmin = false) { termino = true }
        coVerify { repo.guardarTiendaDeTrabajo(9, 3) }
        assertTrue(termino)
    }

    @Test fun administradorNoGuardaTiendaDeTrabajo() = runTest {
        var termino = false
        vm.elegirTienda(tiendaId = 3, usuarioId = 1, esAdmin = true) { termino = true }
        coVerify(exactly = 0) { repo.guardarTiendaDeTrabajo(any(), any()) }
        assertTrue(termino)
    }
}
