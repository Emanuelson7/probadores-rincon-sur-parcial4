package com.duoc.probadores.data

import com.duoc.probadores.data.local.ConfiguracionDao
import com.duoc.probadores.data.local.FilaDao
import com.duoc.probadores.data.local.ProbadorDao
import com.duoc.probadores.data.local.TiendaDao
import com.duoc.probadores.data.local.UsuarioDao
import com.duoc.probadores.data.remote.ApiFitFlow
import com.duoc.probadores.data.remote.AuthApi
import com.duoc.probadores.data.remote.ConfigDto
import com.duoc.probadores.data.remote.CrearTiendaDto
import com.duoc.probadores.data.remote.FilaDto
import com.duoc.probadores.data.remote.MensajeDto
import com.duoc.probadores.data.remote.ProbadorDto
import com.duoc.probadores.data.remote.TiendaResumenDto
import com.duoc.probadores.data.remote.TiendasApi
import com.duoc.probadores.data.remote.UsuarioDto
import com.duoc.probadores.data.repository.ProbadorRepositoryImpl
import com.duoc.probadores.model.ConfiguracionEntity
import com.duoc.probadores.model.EstadoServicio
import com.duoc.probadores.model.FilaEntity
import com.duoc.probadores.model.ProbadorEntity
import com.duoc.probadores.model.TiendaEntity
import com.duoc.probadores.model.UsuarioEntity
import com.duoc.probadores.util.Seguridad
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * Pruebas del REPOSITORIO: se simulan (MockK) los DAOs de Room y las APIs de Retrofit, y se comprueba
 * que cada operación se comporte bien en los TRES escenarios: servidor OK, servidor rechaza (400/409...)
 * y sin conexión (se aplica solo en Room).
 */
class ProbadorRepositoryImplTest {

    private val probadorDao = mockk<ProbadorDao>(relaxUnitFun = true)
    private val configDao = mockk<ConfiguracionDao>(relaxUnitFun = true)
    private val filaDao = mockk<FilaDao>(relaxUnitFun = true)
    private val usuarioDao = mockk<UsuarioDao>(relaxUnitFun = true)
    private val tiendaDao = mockk<TiendaDao>(relaxUnitFun = true)
    private val authApi = mockk<AuthApi>()
    private val tiendasApi = mockk<TiendasApi>()
    private val repo = ProbadorRepositoryImpl(
        probadorDao, configDao, filaDao, usuarioDao, tiendaDao, ApiFitFlow(authApi, tiendasApi)
    )

    // ---------- ayudas ----------

    private val sinRed = IOException("sin red")
    private fun rechazo(codigo: Int = 409) = HttpException(Response.error<Any>(codigo, "".toResponseBody(null)))

    private val libre = ProbadorEntity(id = 1, numero = 1, tiendaId = 4)
    private val ocupado = libre.copy(ocupado = true, horaInicio = 1_000L)

    private fun dtoProbador(id: Int = 1, ocupado: Boolean = false, hora: Long? = null) = ProbadorDto(
        id = id, tiendaId = 4, numero = id, ocupado = ocupado, horaInicio = hora,
        nota = "", estadoServicio = "ACTIVO", motivoServicio = ""
    )

    private fun dtoUsuario(id: Int = 12) = UsuarioDto(
        id = id, nombre = "Ana", rut = "12.345.678-5", correo = "ana@rincon.cl",
        cargo = "Asistente de Probadores", rol = "PERSONAL", tiendaId = 4
    )

    /** Deja listo todo lo que necesita sincronizarTienda(tiendaId) cuando el servidor responde bien. */
    private fun servidorResponde(tiendaId: Int = 4, probadores: List<ProbadorDto> = emptyList()) {
        coEvery { tiendasApi.probadores(tiendaId) } returns probadores
        coEvery { probadorDao.obtenerDeTienda(tiendaId) } returns emptyList()
        coEvery { tiendasApi.configuracion(tiendaId) } returns ConfigDto(15)
        coEvery { tiendasApi.fila(tiendaId) } returns FilaDto(0)
    }

    // ---------- lectura (Flows) ----------

    @Test fun lasLecturasPasanDirectoDesdeRoom() = runTest {
        every { tiendaDao.observarTodas() } returns flowOf(listOf(TiendaEntity(1, "A")))
        every { tiendaDao.observarPorId(1) } returns flowOf(TiendaEntity(1, "A"))
        every { probadorDao.observarPorTienda(1) } returns flowOf(listOf(libre))
        every { probadorDao.observarPorId(1) } returns flowOf(libre)
        every { tiendaDao.observarResumen() } returns flowOf(emptyList())
        assertEquals(1, repo.observarTiendas().first().size)
        assertEquals("A", repo.observarTienda(1).first()?.nombre)
        assertEquals(1, repo.observarProbadores(1).first().size)
        assertEquals(libre, repo.observarProbador(1).first())
        assertTrue(repo.observarResumenTiendas().first().isEmpty())
    }

    @Test fun configuracionYFilaTienenValorPorDefectoSiNoExisten() = runTest {
        every { configDao.observar(3) } returns flowOf(null)
        every { filaDao.observar(3) } returns flowOf(null)
        assertEquals(ConfiguracionEntity(id = 3), repo.observarConfiguracion(3).first())
        assertEquals(FilaEntity(id = 3), repo.observarFila(3).first())
    }

    // ---------- sincronización ----------

    @Test fun sincronizarTiendaGuardaProbadoresConfiguracionYFila() = runTest {
        val local = ocupado.copy(alertado = true, fotoPath = "foto.jpg")
        coEvery { tiendasApi.probadores(4) } returns listOf(dtoProbador(1, ocupado = true, hora = 1_000L))
        coEvery { probadorDao.obtenerDeTienda(4) } returns listOf(local)
        coEvery { tiendasApi.configuracion(4) } returns ConfigDto(20)
        coEvery { tiendasApi.fila(4) } returns FilaDto(5)

        assertTrue(repo.sincronizarTienda(4))

        val guardados = slot<List<ProbadorEntity>>()
        coVerify { probadorDao.insertarTodos(capture(guardados)) }
        // Misma ocupación: se conservan la alerta y la foto, que son propias del celular.
        assertTrue(guardados.captured.first().alertado)
        assertEquals("foto.jpg", guardados.captured.first().fotoPath)
        coVerify { probadorDao.borrarDeTiendaFueraDe(4, listOf(1)) }
        coVerify { configDao.guardar(ConfiguracionEntity(id = 4, tiempoLimiteMin = 20)) }
        coVerify { filaDao.guardar(FilaEntity(id = 4, clientesEsperando = 5)) }
    }

    @Test fun sincronizarTiendaDevuelveFalseSinConexion() = runTest {
        coEvery { tiendasApi.probadores(4) } throws sinRed
        assertFalse(repo.sincronizarTienda(4))
    }

    @Test fun sincronizarTodoDescargaLasTiendas() = runTest {
        coEvery { tiendasApi.tiendas() } returns listOf(TiendaResumenDto(4, "Jumbo X", 1, 0))
        servidorResponde(4, listOf(dtoProbador()))
        assertTrue(repo.sincronizarTodo())
        coVerify { tiendaDao.guardarTodas(listOf(TiendaEntity(4, "Jumbo X"))) }
        coVerify { tiendaDao.borrarFueraDe(listOf(4)) }
    }

    @Test fun sincronizarTodoDevuelveFalseSinConexion() = runTest {
        coEvery { tiendasApi.tiendas() } throws sinRed
        assertFalse(repo.sincronizarTodo())
    }

    // ---------- tiendas ----------

    @Test fun crearTiendaConServidorOk() = runTest {
        coEvery { tiendasApi.crearTienda(CrearTiendaDto("Jumbo Nueva", 4)) } returns TiendaResumenDto(9, "Jumbo Nueva", 4, 0)
        coEvery { tiendasApi.tiendas() } returns emptyList()
        assertTrue(repo.crearTienda("  Jumbo Nueva ", 4))
        coVerify { tiendasApi.crearTienda(CrearTiendaDto("Jumbo Nueva", 4)) }
    }

    @Test fun crearTiendaRechazadaPorElServidor() = runTest {
        coEvery { tiendasApi.crearTienda(any()) } throws rechazo(409)
        assertFalse(repo.crearTienda("Jumbo Repetida", 4))
    }

    @Test fun crearTiendaSinConexionLaCreaEnRoomConSusProbadores() = runTest {
        coEvery { tiendasApi.crearTienda(any()) } throws sinRed
        coEvery { tiendaDao.insertar(any()) } returns 6L
        assertTrue(repo.crearTienda("Jumbo Local", 3))
        coVerify { configDao.insertarSiNoExiste(ConfiguracionEntity(id = 6)) }
        coVerify { filaDao.insertarSiNoExiste(FilaEntity(id = 6)) }
        val lista = slot<List<ProbadorEntity>>()
        coVerify { probadorDao.insertarTodos(capture(lista)) }
        assertEquals(listOf(1, 2, 3), lista.captured.map { it.numero })
        assertTrue(lista.captured.all { it.tiendaId == 6 })
    }

    @Test fun crearTiendaSinConexionConNombreRepetidoFalla() = runTest {
        coEvery { tiendasApi.crearTienda(any()) } throws sinRed
        coEvery { tiendaDao.insertar(any()) } returns -1L
        assertFalse(repo.crearTienda("Jumbo Chicureo", 3))
    }

    // ---------- ocupar / liberar ----------

    @Test fun ocuparUnProbadorInexistenteNoHaceNada() = runTest {
        coEvery { probadorDao.obtener(9) } returns null
        repo.ocupar(9)
        coVerify(exactly = 0) { tiendasApi.ocupar(any()) }
    }

    @Test fun ocuparConServidorSincronizaElEstadoReal() = runTest {
        coEvery { probadorDao.obtener(1) } returns libre
        coEvery { tiendasApi.ocupar(1) } returns dtoProbador(1, ocupado = true, hora = 5L)
        servidorResponde()
        repo.ocupar(1)
        coVerify { tiendasApi.probadores(4) }
    }

    @Test fun ocuparSinConexionLoMarcaOcupadoEnRoom() = runTest {
        coEvery { probadorDao.obtener(1) } returns libre
        coEvery { tiendasApi.ocupar(1) } throws sinRed
        repo.ocupar(1)
        coVerify { probadorDao.actualizar(match { it.id == 1 && it.ocupado && it.horaInicio != null && !it.alertado }) }
    }

    @Test fun sinConexionNoSeOcupaUnProbadorFueraDeServicio() = runTest {
        coEvery { probadorDao.obtener(1) } returns libre.copy(estadoServicio = "EN_REPARACION")
        coEvery { tiendasApi.ocupar(1) } throws sinRed
        repo.ocupar(1)
        coVerify(exactly = 0) { probadorDao.actualizar(any()) }
    }

    @Test fun sinConexionNoSeOcupaUnProbadorYaOcupado() = runTest {
        coEvery { probadorDao.obtener(1) } returns ocupado
        coEvery { tiendasApi.ocupar(1) } throws sinRed
        repo.ocupar(1)
        coVerify(exactly = 0) { probadorDao.actualizar(any()) }
    }

    @Test fun liberarSinConexionLimpiaElProbadorEnRoom() = runTest {
        coEvery { probadorDao.obtener(1) } returns ocupado.copy(nota = "algo", fotoPath = "f.jpg", alertado = true)
        coEvery { tiendasApi.liberar(1) } throws sinRed
        repo.liberar(1)
        coVerify {
            probadorDao.actualizar(libre.copy(ocupado = false, horaInicio = null, alertado = false, nota = "", fotoPath = null))
        }
    }

    @Test fun liberarConServidorBorraLaFotoLocalYSincroniza() = runTest {
        coEvery { probadorDao.obtener(1) } returns ocupado
        coEvery { tiendasApi.liberar(1) } returns dtoProbador(1)
        servidorResponde()
        repo.liberar(1)
        coVerify { probadorDao.limpiarFoto(1) }
        coVerify { tiendasApi.probadores(4) }
    }

    @Test fun liberarUnProbadorInexistenteNoHaceNada() = runTest {
        coEvery { probadorDao.obtener(9) } returns null
        repo.liberar(9)
        coVerify(exactly = 0) { tiendasApi.liberar(any()) }
    }

    // ---------- alerta, nota y foto (locales / mixtas) ----------

    @Test fun marcarAlertadoSoloCambiaLaBanderaLocal() = runTest {
        coEvery { probadorDao.obtener(1) } returns ocupado
        repo.marcarAlertado(1)
        coVerify { probadorDao.actualizar(ocupado.copy(alertado = true)) }
    }

    @Test fun marcarAlertadoDeUnInexistenteNoHaceNada() = runTest {
        coEvery { probadorDao.obtener(9) } returns null
        repo.marcarAlertado(9)
        coVerify(exactly = 0) { probadorDao.actualizar(any()) }
    }

    @Test fun guardarNotaSinConexionLaGuardaEnRoom() = runTest {
        coEvery { probadorDao.obtener(1) } returns libre
        coEvery { tiendasApi.nota(1, any()) } throws sinRed
        repo.guardarNota(1, "Prenda olvidada")
        coVerify { probadorDao.actualizar(libre.copy(nota = "Prenda olvidada")) }
    }

    @Test fun guardarNotaConServidorSincroniza() = runTest {
        coEvery { probadorDao.obtener(1) } returns libre
        coEvery { tiendasApi.nota(1, any()) } returns dtoProbador(1)
        servidorResponde()
        repo.guardarNota(1, "Prenda olvidada")
        coVerify { tiendasApi.probadores(4) }
    }

    @Test fun guardarNotaDeUnInexistenteNoHaceNada() = runTest {
        coEvery { probadorDao.obtener(9) } returns null
        repo.guardarNota(9, "x")
        coVerify(exactly = 0) { tiendasApi.nota(any(), any()) }
    }

    @Test fun laFotoSoloSeGuardaEnElCelular() = runTest {
        coEvery { probadorDao.obtener(1) } returns libre
        repo.guardarFoto(1, "/fotos/1.jpg")
        coVerify { probadorDao.actualizar(libre.copy(fotoPath = "/fotos/1.jpg")) }
    }

    @Test fun guardarFotoDeUnInexistenteNoHaceNada() = runTest {
        coEvery { probadorDao.obtener(9) } returns null
        repo.guardarFoto(9, "/x.jpg")
        coVerify(exactly = 0) { probadorDao.actualizar(any()) }
    }

    // ---------- administrador ----------

    @Test fun agregarProbadorSinConexionUsaElSiguienteNumero() = runTest {
        coEvery { tiendasApi.agregarProbador(4) } throws sinRed
        coEvery { probadorDao.maxNumero(4) } returns 3
        coEvery { probadorDao.insertar(any()) } returns 1L
        repo.agregarProbador(4)
        coVerify { probadorDao.insertar(ProbadorEntity(numero = 4, tiendaId = 4)) }
    }

    @Test fun agregarProbadorEnTiendaSinProbadoresEmpiezaEnUno() = runTest {
        coEvery { tiendasApi.agregarProbador(4) } throws sinRed
        coEvery { probadorDao.maxNumero(4) } returns null
        coEvery { probadorDao.insertar(any()) } returns 1L
        repo.agregarProbador(4)
        coVerify { probadorDao.insertar(ProbadorEntity(numero = 1, tiendaId = 4)) }
    }

    @Test fun agregarProbadorConServidorSincroniza() = runTest {
        coEvery { tiendasApi.agregarProbador(4) } returns dtoProbador(2)
        servidorResponde()
        repo.agregarProbador(4)
        coVerify { tiendasApi.probadores(4) }
    }

    @Test fun eliminarUnProbadorInexistenteDevuelveFalse() = runTest {
        coEvery { probadorDao.obtener(9) } returns null
        assertFalse(repo.eliminarProbador(9))
    }

    @Test fun eliminarConServidorOk() = runTest {
        coEvery { probadorDao.obtener(1) } returns libre
        coEvery { tiendasApi.eliminar(1) } returns MensajeDto("ok")
        servidorResponde()
        assertTrue(repo.eliminarProbador(1))
    }

    @Test fun eliminarRechazadoPorElServidorDevuelveFalse() = runTest {
        coEvery { probadorDao.obtener(1) } returns ocupado
        coEvery { tiendasApi.eliminar(1) } throws rechazo(409)
        servidorResponde()
        assertFalse(repo.eliminarProbador(1))
    }

    @Test fun eliminarSinConexionRespetaQueNoEsteOcupado() = runTest {
        coEvery { tiendasApi.eliminar(any()) } throws sinRed
        coEvery { probadorDao.obtener(1) } returns ocupado
        assertFalse(repo.eliminarProbador(1))
        coVerify(exactly = 0) { probadorDao.eliminar(any()) }

        coEvery { probadorDao.obtener(1) } returns libre
        assertTrue(repo.eliminarProbador(1))
        coVerify { probadorDao.eliminar(1) }
    }

    @Test fun cambiarEstadoConServidorOk() = runTest {
        coEvery { probadorDao.obtener(1) } returns libre
        coEvery { tiendasApi.servicio(1, any()) } returns dtoProbador(1)
        servidorResponde()
        assertTrue(repo.cambiarEstadoServicio(1, EstadoServicio.EN_REPARACION, "Puerta dañada"))
    }

    @Test fun cambiarEstadoRechazadoPorElServidor() = runTest {
        coEvery { probadorDao.obtener(1) } returns ocupado
        coEvery { tiendasApi.servicio(1, any()) } throws rechazo(409)
        servidorResponde()
        assertFalse(repo.cambiarEstadoServicio(1, EstadoServicio.NO_DISPONIBLE, "Espejo roto"))
    }

    @Test fun cambiarEstadoSinConexionSeAplicaEnRoom() = runTest {
        coEvery { tiendasApi.servicio(any(), any()) } throws sinRed
        coEvery { probadorDao.obtener(1) } returns libre
        assertTrue(repo.cambiarEstadoServicio(1, EstadoServicio.EN_REPARACION, "Puerta dañada"))
        coVerify { probadorDao.actualizar(libre.copy(estadoServicio = "EN_REPARACION", motivoServicio = "Puerta dañada")) }
    }

    @Test fun sinConexionUnProbadorOcupadoNoPuedeQuedarFueraDeServicio() = runTest {
        coEvery { tiendasApi.servicio(any(), any()) } throws sinRed
        coEvery { probadorDao.obtener(1) } returns ocupado
        assertFalse(repo.cambiarEstadoServicio(1, EstadoServicio.NO_DISPONIBLE, "Espejo roto"))
        coVerify(exactly = 0) { probadorDao.actualizar(any()) }
    }

    @Test fun cambiarEstadoDeUnInexistenteDevuelveFalse() = runTest {
        coEvery { probadorDao.obtener(9) } returns null
        assertFalse(repo.cambiarEstadoServicio(9, EstadoServicio.ACTIVO, ""))
    }

    // ---------- configuración y fila ----------

    @Test fun guardarTiempoLimiteSinConexionVaARoom() = runTest {
        coEvery { tiendasApi.guardarConfiguracion(any(), any()) } throws sinRed
        repo.guardarTiempoLimite(2, 30)
        coVerify { configDao.guardar(ConfiguracionEntity(id = 2, tiempoLimiteMin = 30)) }
    }

    @Test fun guardarTiempoLimiteConServidorSincroniza() = runTest {
        coEvery { tiendasApi.guardarConfiguracion(4, any()) } returns ConfigDto(30)
        servidorResponde()
        repo.guardarTiempoLimite(4, 30)
        coVerify { tiendasApi.configuracion(4) }
    }

    @Test fun laFilaSinConexionNuncaQuedaNegativa() = runTest {
        coEvery { tiendasApi.cambiarFila(any(), any()) } throws sinRed
        coEvery { filaDao.obtener(1) } returns FilaEntity(id = 1, clientesEsperando = 2)
        repo.cambiarFila(1, -5)
        coVerify { filaDao.guardar(FilaEntity(id = 1, clientesEsperando = 0)) }
        repo.cambiarFila(1, +1)
        coVerify { filaDao.guardar(FilaEntity(id = 1, clientesEsperando = 3)) }
    }

    @Test fun laFilaSinRegistroPartedesdeCero() = runTest {
        coEvery { tiendasApi.cambiarFila(any(), any()) } throws sinRed
        coEvery { filaDao.obtener(1) } returns null
        repo.cambiarFila(1, +1)
        coVerify { filaDao.guardar(FilaEntity(id = 1, clientesEsperando = 1)) }
    }

    @Test fun cambiarFilaConServidorSincroniza() = runTest {
        coEvery { tiendasApi.cambiarFila(4, any()) } returns FilaDto(1)
        servidorResponde()
        repo.cambiarFila(4, +1)
        coVerify { tiendasApi.fila(4) }
    }

    // ---------- usuarios ----------

    @Test fun registrarConServidorGuardaElUsuarioConSuIdRemoto() = runTest {
        coEvery { authApi.registro(any()) } returns dtoUsuario(12)
        assertTrue(repo.registrar("Ana", "12.345.678-5", "ana@rincon.cl", "Asistente de Probadores", "Clave123", true, "PERSONAL", 4))
        val guardado = slot<UsuarioEntity>()
        coVerify { usuarioDao.guardar(capture(guardado)) }
        assertEquals(12, guardado.captured.id)
        assertEquals(Seguridad.hash("Clave123"), guardado.captured.claveHash)   // nunca la clave en texto plano
    }

    @Test fun registrarConCorreoRepetidoEnElServidorDevuelveFalse() = runTest {
        coEvery { authApi.registro(any()) } throws rechazo(409)
        assertFalse(repo.registrar("Ana", "12.345.678-5", "ana@rincon.cl", "Cargo", "Clave123", true, "PERSONAL", 4))
    }

    @Test fun registrarSinConexionLoGuardaEnRoomNormalizandoElCorreo() = runTest {
        coEvery { authApi.registro(any()) } throws sinRed
        coEvery { usuarioDao.insertar(any()) } returns 5L
        assertTrue(repo.registrar(" Ana ", "12.345.678-5", "  ANA@Rincon.cl ", "Cargo", "Clave123", true, "PERSONAL", 4))
        val u = slot<UsuarioEntity>()
        coVerify { usuarioDao.insertar(capture(u)) }
        assertEquals("ana@rincon.cl", u.captured.correo)
        assertEquals("Ana", u.captured.nombre)
    }

    @Test fun registrarSinConexionConCorreoExistenteDevuelveFalse() = runTest {
        coEvery { authApi.registro(any()) } throws sinRed
        coEvery { usuarioDao.insertar(any()) } returns -1L
        assertFalse(repo.registrar("Ana", "12.345.678-5", "ana@rincon.cl", "Cargo", "Clave123", true, "PERSONAL", 4))
    }

    @Test fun iniciarSesionConServidorDevuelveElUsuario() = runTest {
        coEvery { authApi.login(any()) } returns dtoUsuario(12)
        val u = repo.iniciarSesion("ANA@rincon.cl ", "Clave123")
        assertNotNull(u)
        assertEquals(12, u!!.id)
        assertEquals("PERSONAL", u.rol)
        coVerify { usuarioDao.guardar(any()) }
    }

    @Test fun iniciarSesionRechazadaDevuelveNull() = runTest {
        coEvery { authApi.login(any()) } throws rechazo(401)
        assertNull(repo.iniciarSesion("ana@rincon.cl", "mala"))
    }

    @Test fun iniciarSesionSinConexionUsaLaCopiaLocal() = runTest {
        coEvery { authApi.login(any()) } throws sinRed
        val local = UsuarioEntity(id = 1, nombre = "Ana", correo = "ana@rincon.cl", claveHash = Seguridad.hash("Clave123"))
        coEvery { usuarioDao.buscarPorCorreo("ana@rincon.cl") } returns local
        assertEquals(local, repo.iniciarSesion("ana@rincon.cl", "Clave123"))
        assertNull(repo.iniciarSesion("ana@rincon.cl", "OtraClave1"))
    }

    @Test fun iniciarSesionSinConexionConCorreoDesconocidoDevuelveNull() = runTest {
        coEvery { authApi.login(any()) } throws sinRed
        coEvery { usuarioDao.buscarPorCorreo(any()) } returns null
        assertNull(repo.iniciarSesion("nadie@rincon.cl", "Clave123"))
    }

    @Test fun laTiendaDeTrabajoSoloSeEnviaAlServidorSiLaSesionFueRemota() = runTest {
        // Sesión local (sin haber iniciado sesión contra el servidor): solo se guarda en Room.
        repo.guardarTiendaDeTrabajo(12, 4)
        coVerify(exactly = 0) { authApi.cambiarTienda(any(), any()) }
        coVerify { usuarioDao.cambiarTienda(12, 4) }

        // Sesión remota: además se avisa al servidor.
        coEvery { authApi.login(any()) } returns dtoUsuario(12)
        coEvery { authApi.cambiarTienda(any(), any()) } returns MensajeDto("ok")
        repo.iniciarSesion("ana@rincon.cl", "Clave123")
        repo.guardarTiendaDeTrabajo(12, 5)
        coVerify { authApi.cambiarTienda(12, any()) }
        coVerify { usuarioDao.cambiarTienda(12, 5) }
    }

    // ---------- datos de ejemplo ----------

    @Test fun siembraLasTresTiendasDeEjemploYLasCuentasDePrueba() = runTest {
        val tiendas = listOf(TiendaEntity(1, "Jumbo Chicureo"), TiendaEntity(2, "Jumbo Costanera"), TiendaEntity(3, "Jumbo Chamisero"))
        coEvery { tiendaDao.contar() } returns 0
        coEvery { tiendaDao.insertar(any()) } returns 1L
        coEvery { tiendaDao.obtenerTodas() } returns tiendas
        coEvery { probadorDao.contarPorTienda(any()) } returns 0
        coEvery { usuarioDao.insertar(any()) } returns 1L

        repo.sembrarDatosSiVacio()

        coVerify(exactly = 3) { tiendaDao.insertar(any()) }
        coVerify(exactly = 4) { usuarioDao.insertar(any()) }          // 3 asistentes + 1 administrador
        val listas = mutableListOf<List<ProbadorEntity>>()
        coVerify(exactly = 3) { probadorDao.insertarTodos(capture(listas)) }
        assertEquals(listOf(8, 12, 6), listas.map { it.size })        // Chicureo, Costanera, Chamisero
        assertEquals("EN_REPARACION", listas[1].first { it.numero == 4 }.estadoServicio)
        assertEquals("NO_DISPONIBLE", listas[2].first { it.numero == 2 }.estadoServicio)
    }

    @Test fun unaTiendaCreadaPorElAdminNuncaSeRellenaSola() = runTest {
        coEvery { tiendaDao.contar() } returns 1
        coEvery { tiendaDao.obtenerTodas() } returns listOf(TiendaEntity(9, "Mi Tienda"))
        coEvery { usuarioDao.insertar(any()) } returns 1L

        repo.sembrarDatosSiVacio()

        coVerify(exactly = 0) { tiendaDao.insertar(any()) }
        coVerify(exactly = 0) { probadorDao.insertarTodos(any()) }
        coVerify { configDao.insertarSiNoExiste(ConfiguracionEntity(id = 9)) }
        coVerify { filaDao.insertarSiNoExiste(FilaEntity(id = 9)) }
    }
}
