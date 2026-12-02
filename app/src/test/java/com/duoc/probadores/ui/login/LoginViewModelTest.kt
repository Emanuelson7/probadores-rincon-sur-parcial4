package com.duoc.probadores.ui.login

import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.model.UsuarioEntity
import com.duoc.probadores.util.MainDispatcherRule
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class LoginViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private lateinit var repo: ProbadorRepository
    private lateinit var vm: LoginViewModel

    @Before
    fun setUp() {
        repo = mockk()
        vm = LoginViewModel(repo)
    }

    @Test
    fun validacionEnVivoDetectaCorreoYClaveInvalidos() {
        vm.onCorreoChange("correo_invalido")
        assertNotNull(vm.errorCorreo)

        vm.onCorreoChange("operador@rincon.cl")
        assertNull(vm.errorCorreo)

        vm.onClaveChange("123")
        assertNotNull(vm.errorClave)

        vm.onClaveChange("Clave123")
        assertNull(vm.errorClave)
    }

    @Test
    fun iniciarSesionConCamposVaciosNoLlamaAlRepositorio() {
        var navego = false
        vm.iniciarSesion { navego = true }

        assertNotNull(vm.errorCorreo)
        assertNotNull(vm.errorClave)
        assertFalse(navego)
        coVerify(exactly = 0) { repo.iniciarSesion(any(), any()) }
    }

    @Test
    fun iniciarSesionCredencialesIncorrectasMuestraErrorGeneral() {
        coEvery { repo.iniciarSesion("operador@rincon.cl", "Clave123") } returns null

        vm.onCorreoChange("operador@rincon.cl")
        vm.onClaveChange("Clave123")
        var navego = false
        vm.iniciarSesion { navego = true }

        assertEquals("Correo o contraseña incorrectos", vm.errorGeneral)
        assertFalse(navego)
        assertFalse(vm.cargando)
    }

    @Test
    fun iniciarSesionExitosaInvocaCallbackConUsuario() {
        val esperado = UsuarioEntity(1, "Operador", "operador@rincon.cl", "hash", rol = "PERSONAL", tiendaId = 2)
        coEvery { repo.iniciarSesion("operador@rincon.cl", "Clave123") } returns esperado

        vm.onCorreoChange("operador@rincon.cl")
        vm.onClaveChange("Clave123")
        var recibido: UsuarioEntity? = null
        vm.iniciarSesion { recibido = it }

        assertEquals(esperado, recibido)
        assertNull(vm.errorGeneral)
        assertFalse(vm.cargando)
    }
}
