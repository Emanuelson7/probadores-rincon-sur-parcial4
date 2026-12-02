package com.duoc.probadores.ui

import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.model.ConfiguracionEntity
import com.duoc.probadores.model.ProbadorEntity
import com.duoc.probadores.ui.configuracion.ConfiguracionViewModel
import com.duoc.probadores.ui.detalle.DetalleViewModel
import com.duoc.probadores.ui.tiendas.TiendasViewModel
import com.duoc.probadores.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class TiendasDetalleConfiguracionViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private lateinit var repo: ProbadorRepository

    @Before
    fun setUp() {
        repo = mockk(relaxed = true)
        every { repo.observarResumenTiendas() } returns flowOf(emptyList())
        every { repo.observarConfiguracion(1) } returns flowOf(ConfiguracionEntity(1, 15))
        every { repo.observarProbador(3) } returns flowOf(ProbadorEntity(id = 3, numero = 1, nota = "Nota inicial", tiendaId = 1))
    }

    @Test
    fun tiendasViewModelValidaYCreaTienda() {
        coEvery { repo.crearTienda("Jumbo Ñuñoa", 6) } returns true
        val vm = TiendasViewModel(repo)

        vm.abrirDialogo()
        assertTrue(vm.mostrarDialogo)

        vm.onNombreChange("Jumbo Ñuñoa")
        vm.onCantidadChange("6a") // filtra letras
        assertEquals("6", vm.cantidad)

        vm.crear()
        assertFalse(vm.mostrarDialogo)
        assertEquals("Tienda creada", vm.mensaje)
    }

    @Test
    fun tiendasViewModelElegirTiendaGuardaSoloParaPersonal() {
        val vm = TiendasViewModel(repo)
        var terminado = false

        vm.elegirTienda(tiendaId = 2, usuarioId = 10, esAdmin = true) { terminado = true }
        assertTrue(terminado)
        coVerify(exactly = 0) { repo.guardarTiendaDeTrabajo(any(), any()) }

        vm.elegirTienda(tiendaId = 2, usuarioId = 10, esAdmin = false) { }
        coVerify { repo.guardarTiendaDeTrabajo(10, 2) }
    }

    @Test
    fun detalleViewModelOcupaLiberaYGuardaReporte() {
        val vm = DetalleViewModel(repo, id = 3, tiendaId = 1)
        assertEquals("Nota inicial", vm.nota)

        vm.ocupar()
        coVerify { repo.ocupar(3) }

        vm.onNotaChange("abc")
        vm.guardarReporte()
        assertNotNull(vm.errorNota)

        vm.onNotaChange("Prenda dejada en gancho")
        vm.guardarReporte()
        assertNull(vm.errorNota)
        assertEquals("Reporte guardado", vm.mensaje)
        coVerify { repo.guardarNota(3, "Prenda dejada en gancho") }

        vm.liberar()
        assertEquals("", vm.nota)
        coVerify { repo.liberar(3) }
    }

    @Test
    fun configuracionViewModelCargaYGuardaTiempoLimite() {
        val vm = ConfiguracionViewModel(repo, tiendaId = 1)
        assertEquals("15", vm.tiempo)

        vm.onTiempoChange("25")
        vm.guardar()

        assertTrue(vm.guardado)
        coVerify { repo.guardarTiempoLimite(1, 25) }
    }
}
