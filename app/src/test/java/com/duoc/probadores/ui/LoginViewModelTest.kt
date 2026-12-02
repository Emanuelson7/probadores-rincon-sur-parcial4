package com.duoc.probadores.ui

import com.duoc.probadores.MainDispatcherRule
import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.model.UsuarioEntity
import com.duoc.probadores.ui.login.LoginViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class LoginViewModelTest {

    @get:Rule val reglaMain = MainDispatcherRule()

    private val repo = mockk<ProbadorRepository>()
    private lateinit var vm: LoginViewModel

    // Se crea en @Before (no al declarar el campo): así la regla ya cambió Dispatchers.Main
    // y el init del ViewModel puede lanzar corrutinas sin fallar.
    @Before fun crearViewModel() {
        vm = LoginViewModel(repo)
    }
    private val usuario = UsuarioEntity(id = 1, nombre = "Ana", correo = "ana@rincon.cl", claveHash = "x")

    @Test fun correoInvalidoMuestraErrorEnVivo() {
        vm.onCorreoChange("correo-malo")
        assertNotNull(vm.errorCorreo)
        vm.onCorreoChange("ana@rincon.cl")
        assertNull(vm.errorCorreo)
    }

    @Test fun claveCortaMuestraErrorEnVivo() {
        vm.onClaveChange("123")
        assertNotNull(vm.errorClave)
        vm.onClaveChange("Clave123")
        assertNull(vm.errorClave)
    }

    @Test fun escribirLimpiaElErrorGeneral() = runTest {
        coEvery { repo.iniciarSesion(any(), any()) } returns null
        vm.onCorreoChange("ana@rincon.cl"); vm.onClaveChange("Clave123")
        vm.iniciarSesion { }
        assertNotNull(vm.errorGeneral)
        vm.onClaveChange("Clave1234")
        assertNull(vm.errorGeneral)
    }

    @Test fun conCamposInvalidosNoSeLlamaAlRepositorio() = runTest {
        var navego = false
        vm.iniciarSesion { navego = true }
        assertNotNull(vm.errorCorreo)
        assertNotNull(vm.errorClave)
        assertFalse(navego)
        coVerify(exactly = 0) { repo.iniciarSesion(any(), any()) }
    }

    @Test fun credencialesCorrectasLlamanAOnExito() = runTest {
        coEvery { repo.iniciarSesion("ana@rincon.cl", "Clave123") } returns usuario
        vm.onCorreoChange("ana@rincon.cl"); vm.onClaveChange("Clave123")
        var recibido: UsuarioEntity? = null
        vm.iniciarSesion { recibido = it }
        assertEquals(usuario, recibido)
        assertNull(vm.errorGeneral)
        assertFalse(vm.cargando)
    }

    @Test fun credencialesIncorrectasMuestranMensajeGeneral() = runTest {
        coEvery { repo.iniciarSesion(any(), any()) } returns null
        vm.onCorreoChange("ana@rincon.cl"); vm.onClaveChange("ClaveMala1")
        var navego = false
        vm.iniciarSesion { navego = true }
        assertEquals("Correo o contraseña incorrectos", vm.errorGeneral)
        assertFalse(navego)
        assertFalse(vm.cargando)
        assertTrue(vm.correo.isNotEmpty())
    }
}
