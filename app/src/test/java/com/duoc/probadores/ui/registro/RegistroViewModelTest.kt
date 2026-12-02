package com.duoc.probadores.ui.registro

import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.domain.CARGO_ADMIN
import com.duoc.probadores.domain.ROL_ADMIN
import com.duoc.probadores.domain.ROL_PERSONAL
import com.duoc.probadores.model.TiendaEntity
import com.duoc.probadores.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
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

    @get:Rule
    val mainRule = MainDispatcherRule()

    private lateinit var repo: ProbadorRepository
    private val tiendasFlow = MutableStateFlow(listOf(TiendaEntity(1, "Jumbo Chicureo"), TiendaEntity(2, "Jumbo Costanera")))
    private lateinit var vm: RegistroViewModel

    @Before
    fun setUp() {
        repo = mockk(relaxed = true)
        every { repo.observarTiendas() } returns tiendasFlow
        vm = RegistroViewModel(repo)
    }

    @Test
    fun formateoDeRutYValidacionDeClavesFuncionanEnVivo() {
        vm.onRutChange("123456785")
        assertEquals("12.345.678-5", vm.rut)
        assertNull(vm.errorRut)

        vm.onClaveChange("Clave123!")
        vm.onConfirmarChange("OtraClave")
        assertNotNull(vm.errorConfirmar)

        vm.onConfirmarChange("Clave123!")
        assertNull(vm.errorConfirmar)
        assertEquals("Muy fuerte", vm.fuerza.etiqueta)
    }

    @Test
    fun registroDePersonalValidaTiendaYCreaCuenta() = runTest {
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.tiendas.collect() }
        coEvery { repo.registrar(any(), any(), any(), any(), any(), any(), any(), any()) } returns true

        vm.onNombreChange("Camila Soto")
        vm.onRutChange("123456785")
        vm.onCorreoChange("camila@rincon.cl")
        vm.onCargoChange("Asistente de Probadores")
        vm.onTiendaChange("Jumbo Costanera")
        vm.onClaveChange("Clave123")
        vm.onConfirmarChange("Clave123")
        vm.onAceptarTerminosChange(true)

        vm.registrar()

        assertTrue(vm.registrado)
        coVerify {
            repo.registrar("Camila Soto", "12.345.678-5", "camila@rincon.cl", "Asistente de Probadores", "Clave123", true, ROL_PERSONAL, 2)
        }
        job.cancel()
    }

    @Test
    fun registroDeAdministradorNoExigeTiendaYAsignaRolAdmin() = runTest {
        coEvery { repo.registrar(any(), any(), any(), any(), any(), any(), any(), any()) } returns true

        vm.onNombreChange("Jefe Tienda")
        vm.onRutChange("123456785")
        vm.onCorreoChange("jefe@rincon.cl")
        vm.onCargoChange(CARGO_ADMIN)
        vm.onClaveChange("Clave123")
        vm.onConfirmarChange("Clave123")
        vm.onAceptarTerminosChange(true)

        assertTrue(vm.esAdministrador)
        assertNull(vm.errorTienda)

        vm.registrar()

        assertTrue(vm.registrado)
        coVerify { repo.registrar(any(), any(), any(), CARGO_ADMIN, any(), true, ROL_ADMIN, 0) }
    }

    @Test
    fun correoDuplicadoMuestraMensajeDeError() = runTest {
        coEvery { repo.registrar(any(), any(), any(), any(), any(), any(), any(), any()) } returns false

        vm.onNombreChange("Jefe Tienda")
        vm.onRutChange("123456785")
        vm.onCorreoChange("duplicado@rincon.cl")
        vm.onCargoChange(CARGO_ADMIN)
        vm.onClaveChange("Clave123")
        vm.onConfirmarChange("Clave123")
        vm.onAceptarTerminosChange(true)

        vm.registrar()

        assertFalse(vm.registrado)
        assertEquals("Ese correo ya está registrado", vm.errorCorreo)
    }
}
