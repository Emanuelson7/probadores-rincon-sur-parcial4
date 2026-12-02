package com.duoc.probadores.ui.panel

import com.duoc.probadores.data.external.FeriadoDto
import com.duoc.probadores.data.external.FeriadosApi
import com.duoc.probadores.data.repository.ProbadorRepository
import com.duoc.probadores.domain.EstadoProbador
import com.duoc.probadores.model.ConfiguracionEntity
import com.duoc.probadores.model.FilaEntity
import com.duoc.probadores.model.ProbadorEntity
import com.duoc.probadores.model.TiendaEntity
import com.duoc.probadores.util.MainDispatcherRule
import com.duoc.probadores.util.Notificador
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class PanelViewModelTest {

    @get:Rule
    val mainRule = MainDispatcherRule()

    private lateinit var repo: ProbadorRepository
    private lateinit var notificador: Notificador
    private lateinit var feriadosApi: FeriadosApi

    private val probadoresFlow = MutableStateFlow<List<ProbadorEntity>>(emptyList())
    private val configFlow = MutableStateFlow(ConfiguracionEntity(id = 1, tiempoLimiteMin = 15))
    private val filaFlow = MutableStateFlow(FilaEntity(id = 1, clientesEsperando = 2))
    private val tiendaFlow = MutableStateFlow<TiendaEntity?>(TiendaEntity(1, "Jumbo Chicureo"))

    @Before
    fun setUp() {
        repo = mockk(relaxed = true)
        notificador = mockk(relaxed = true)
        feriadosApi = mockk()

        every { repo.observarProbadores(1) } returns probadoresFlow
        every { repo.observarConfiguracion(1) } returns configFlow
        every { repo.observarFila(1) } returns filaFlow
        every { repo.observarTienda(1) } returns tiendaFlow
    }

    @Test
    fun cargaProximoFeriadoDesdeApiExternaSinAfectarElPanel() = runTest {
        coEvery { feriadosApi.feriadosChile(any()) } returns listOf(
            FeriadoDto("2099-09-18", "Fiestas Patrias", "National Day")
        )

        val vm = PanelViewModel(repo, notificador, feriadosApi, tiendaId = 1)

        assertFalse(vm.feriado.value.cargando)
        assertFalse(vm.feriado.value.error)
        assertNotNull(vm.feriado.value.feriado)
        assertEquals("Fiestas Patrias", vm.feriado.value.feriado?.localName)
    }

    @Test
    fun errorEnApiExternaMarcaErrorEnFeriadoPeroNoBloqueaPanel() = runTest {
        coEvery { feriadosApi.feriadosChile(any()) } throws IOException("Sin internet")

        val vm = PanelViewModel(repo, notificador, feriadosApi, tiendaId = 1)

        assertFalse(vm.feriado.value.cargando)
        assertTrue(vm.feriado.value.error)
    }

    @Test
    fun calculaEstadosDeProbadoresYDisparaAlertaCuandoHayUsoProlongado() = runTest {
        coEvery { feriadosApi.feriadosChile(any()) } returns emptyList()
        val hace20Min = System.currentTimeMillis() - 20 * 60_000L
        probadoresFlow.value = listOf(
            ProbadorEntity(id = 1, numero = 1, ocupado = false, tiendaId = 1),
            ProbadorEntity(id = 2, numero = 2, ocupado = true, horaInicio = hace20Min, alertado = false, tiendaId = 1),
            ProbadorEntity(id = 3, numero = 3, ocupado = false, estadoServicio = "EN_REPARACION", tiendaId = 1)
        )

        val vm = PanelViewModel(repo, notificador, feriadosApi, tiendaId = 1)
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.estado.collect() }

        val ui = vm.estado.value
        assertEquals("Jumbo Chicureo", ui.nombreTienda)
        assertEquals(1, ui.libres)
        assertEquals(1, ui.ocupados)
        assertEquals(1, ui.fueraServicio)
        assertEquals(2, ui.clientesEsperando)
        assertEquals(EstadoProbador.PROLONGADO, ui.probadores.first { it.entidad.id == 2 }.estado)

        verify(atLeast = 1) { notificador.alertarUsoProlongado(2, any()) }
        coVerify(atLeast = 1) { repo.marcarAlertado(2) }
        job.cancel()
    }

    @Test
    fun sumarYRestarFilaDeleganAlRepositorio() = runTest {
        coEvery { feriadosApi.feriadosChile(any()) } returns emptyList()
        val vm = PanelViewModel(repo, notificador, feriadosApi, tiendaId = 1)

        vm.sumarFila()
        vm.restarFila()

        coVerify { repo.cambiarFila(1, +1) }
        coVerify { repo.cambiarFila(1, -1) }
    }
}
