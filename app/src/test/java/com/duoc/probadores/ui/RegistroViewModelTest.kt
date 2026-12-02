package com.duoc.probadores.ui

import com.duoc.probadores.MainDispatcherRule
import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.domain.CARGO_ADMIN
import com.duoc.probadores.domain.ROL_ADMIN
import com.duoc.probadores.domain.ROL_PERSONAL
import com.duoc.probadores.model.TiendaEntity
import com.duoc.probadores.ui.registro.RegistroViewModel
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

class RegistroViewModelTest {

    @get:Rule val reglaMain = MainDispatcherRule()

    private val repo = mockk<ProbadorRepository>().also {
        coEvery { it.observarTiendas() } returns flowOf(listOf(TiendaEntity(7, "Jumbo Chicureo")))
        coEvery { it.sincronizarTodo() } returns true
    }
    private lateinit var vm: RegistroViewModel

    // Se crea en @Before (no al declarar el campo): así la regla ya cambió Dispatchers.Main
    // y el init del ViewModel puede lanzar corrutinas sin fallar.
    @Before fun crearViewModel() {
        vm = RegistroViewModel(repo)
    }

    /** Rellena el formulario con datos válidos (RUT 12.345.678-5 tiene dígito verificador correcto). */
    private fun llenarFormulario(cargo: String = "Asistente de Probadores") {
        vm.onNombreChange("Ana Pérez")
        vm.onRutChange("123456785")
        vm.onCorreoChange("ana@rincon.cl")
        vm.onCargoChange(cargo)
        vm.onTiendaChange("Jumbo Chicureo")
        vm.onClaveChange("Clave123")
        vm.onConfirmarChange("Clave123")
        vm.onAceptarTerminosChange(true)
    }

    @Test fun alIniciarSincronizaLasTiendas() = runTest {
        coVerify { repo.sincronizarTodo() }
    }

    @Test fun validacionesEnVivoPorCampo() {
        vm.onNombreChange("A"); assertNotNull(vm.errorNombre)
        vm.onCorreoChange("x"); assertNotNull(vm.errorCorreo)
        vm.onCargoChange(""); assertNotNull(vm.errorCargo)
        vm.onTiendaChange(""); assertNotNull(vm.errorTienda)
        vm.onClaveChange("abc"); assertNotNull(vm.errorClave)
        vm.onAceptarTerminosChange(false); assertNotNull(vm.errorTerminos)
        vm.onAceptarTerminosChange(true); assertNull(vm.errorTerminos)
    }

    @Test fun rutSeFormateaYSeValida() {
        vm.onRutChange("123456785")
        assertEquals("12.345.678-5", vm.rut)
        assertNull(vm.errorRut)
        vm.onRutChange("123456780")
        assertNotNull(vm.errorRut)
    }

    @Test fun confirmarClaveSeRevalidaSiCambiaLaClave() {
        vm.onClaveChange("Clave123")
        vm.onConfirmarChange("Clave123")
        assertNull(vm.errorConfirmar)
        vm.onClaveChange("Otra12345")
        assertNotNull(vm.errorConfirmar)
    }

    @Test fun elCargoAdministradorNoNecesitaTienda() {
        vm.onTiendaChange("")
        assertNotNull(vm.errorTienda)
        vm.onCargoChange(CARGO_ADMIN)
        assertTrue(vm.esAdministrador)
        assertNull(vm.errorTienda)
    }

    @Test fun fuerzaDeClaveSeCalculaSola() {
        vm.onClaveChange("Clave123!")
        assertEquals(4, vm.fuerza.puntaje)
    }

    @Test fun formularioVacioNoLlamaAlRepositorio() = runTest {
        vm.registrar()
        assertNotNull(vm.errorNombre)
        assertNotNull(vm.errorTerminos)
        assertFalse(vm.registrado)
        coVerify(exactly = 0) { repo.registrar(any(), any(), any(), any(), any(), any(), any(), any()) }
    }

    @Test fun personalSeRegistraEnLaTiendaElegida() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.tiendas.collect { } }
        coEvery { repo.registrar(any(), any(), any(), any(), any(), any(), any(), any()) } returns true
        llenarFormulario()
        vm.registrar()
        assertTrue(vm.registrado)
        coVerify { repo.registrar("Ana Pérez", "12.345.678-5", "ana@rincon.cl", "Asistente de Probadores", "Clave123", true, ROL_PERSONAL, 7) }
    }

    @Test fun administradorSeRegistraConRolAdminYTiendaCero() = runTest {
        coEvery { repo.registrar(any(), any(), any(), any(), any(), any(), any(), any()) } returns true
        llenarFormulario(cargo = CARGO_ADMIN)
        vm.registrar()
        assertTrue(vm.registrado)
        coVerify { repo.registrar(any(), any(), any(), CARGO_ADMIN, any(), true, ROL_ADMIN, 0) }
    }

    @Test fun correoRepetidoMuestraError() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.tiendas.collect { } }
        coEvery { repo.registrar(any(), any(), any(), any(), any(), any(), any(), any()) } returns false
        llenarFormulario()
        vm.registrar()
        assertFalse(vm.registrado)
        assertEquals("Ese correo ya está registrado", vm.errorCorreo)
        assertFalse(vm.cargando)
    }

    @Test fun tiendaInexistenteNoRegistra() = runTest {
        // Sin recolectar vm.tiendas la lista está vacía: la tienda elegida no se encuentra.
        llenarFormulario()
        vm.registrar()
        assertEquals("Selecciona una tienda", vm.errorTienda)
        assertFalse(vm.registrado)
        coVerify(exactly = 0) { repo.registrar(any(), any(), any(), any(), any(), any(), any(), any()) }
    }
}
