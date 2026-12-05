
package com.duoc.probadores.data.repository

import com.duoc.probadores.data.local.ConfiguracionDao
import com.duoc.probadores.data.local.FilaDao
import com.duoc.probadores.data.local.ProbadorDao
import com.duoc.probadores.data.local.TiendaDao
import com.duoc.probadores.data.local.UsuarioDao
import com.duoc.probadores.data.remote.ApiFitFlow
import com.duoc.probadores.data.remote.AuthApi
import com.duoc.probadores.data.remote.ConfigDto
import com.duoc.probadores.data.remote.FilaDto
import com.duoc.probadores.data.remote.ProbadorDto
import com.duoc.probadores.data.remote.TiendaResumenDto
import com.duoc.probadores.data.remote.TiendasApi
import com.duoc.probadores.data.remote.UsuarioDto
import com.duoc.probadores.model.ConfiguracionEntity
import com.duoc.probadores.model.EstadoServicio
import com.duoc.probadores.model.FilaEntity
import com.duoc.probadores.model.ProbadorEntity
import com.duoc.probadores.model.TiendaEntity
import com.duoc.probadores.model.UsuarioEntity
import com.duoc.probadores.util.Seguridad
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ProbadorRepositoryImplTest {

    private lateinit var probadorDao: ProbadorDao
    private lateinit var configDao: ConfiguracionDao
    private lateinit var filaDao: FilaDao
    private lateinit var usuarioDao: UsuarioDao
    private lateinit var tiendaDao: TiendaDao
    private lateinit var authApi: AuthApi
    private lateinit var tiendasApi: TiendasApi
    private lateinit var repo: ProbadorRepositoryImpl

    @Before
    fun setUp() {
        probadorDao = mockk(relaxed = true)
        configDao = mockk(relaxed = true)
        filaDao = mockk(relaxed = true)
        usuarioDao = mockk(relaxed = true)
        tiendaDao = mockk(relaxed = true)
        authApi = mockk(relaxed = true)
        tiendasApi = mockk(relaxed = true)

        repo = ProbadorRepositoryImpl(
            probadorDao,
            configDao,
            filaDao,
            usuarioDao,
            tiendaDao,
            ApiFitFlow(authApi, tiendasApi)
        )
    }

    private fun httpException(code: Int): HttpException {
        val body = "error".toResponseBody(
            "application/json".toMediaType()
        )

        return HttpException(
            Response.error<Any>(code, body)
        )
    }

    @Test
    fun sincronizarTodoDescargaTiendasProbadoresConfigYFila() = runTest {
        coEvery { tiendasApi.tiendas() } returns listOf(
            TiendaResumenDto(1, "Jumbo Chicureo", 2, 0)
        )

        coEvery { tiendasApi.probadores(1) } returns listOf(
            ProbadorDto(10, 1, 1, true, 1000L, "Nota", "ACTIVO", "")
        )

        coEvery { probadorDao.obtenerDeTienda(1) } returns listOf(
            ProbadorEntity(
                id = 10,
                numero = 1,
                ocupado = true,
                horaInicio = 1000L,
                alertado = true,
                fotoPath = "/foto.jpg",
                tiendaId = 1
            )
        )

        coEvery { tiendasApi.configuracion(1) } returns ConfigDto(20)
        coEvery { tiendasApi.fila(1) } returns FilaDto(4)

        val ok = repo.sincronizarTodo()

        assertTrue(ok)

        coVerify {
            tiendaDao.guardarTodas(
                listOf(TiendaEntity(1, "Jumbo Chicureo"))
            )
        }

        coVerify {
            tiendaDao.borrarFueraDe(listOf(1))
        }

        coVerify {
            probadorDao.insertarTodos(match {
                it.size == 1 &&
                        it[0].alertado &&
                        it[0].fotoPath == "/foto.jpg"
            })
        }

        coVerify {
            configDao.guardar(ConfiguracionEntity(1, 20))
        }

        coVerify {
            filaDao.guardar(FilaEntity(1, 4))
        }
    }

    @Test
    fun sincronizarTodoDevuelveFalseSiFallaLaRed() = runTest {
        coEvery {
            tiendasApi.tiendas()
        } throws IOException("Sin red")

        assertFalse(repo.sincronizarTodo())
    }

    @Test
    fun iniciarSesionConServidorGuardaUsuarioEnRoom() = runTest {
        coEvery {
            authApi.login(any())
        } returns UsuarioDto(
            id = 5,
            nombre = "Ana",
            rut = "12.345.678-5",
            correo = "ana@rincon.cl",
            cargo = "Asistente",
            rol = "PERSONAL",
            tiendaId = 2
        )

        val usuario = repo.iniciarSesion(
            "Ana@Rincon.cl ",
            "Clave123"
        )

        assertNotNull(usuario)
        assertEquals(5, usuario?.id)
        assertEquals(2, usuario?.tiendaId)

        coVerify {
            usuarioDao.guardar(match {
                it.correo == "ana@rincon.cl" &&
                        it.claveHash == Seguridad.hash("Clave123")
            })
        }
    }

    @Test
    fun iniciarSesionRechazadaPorServidorDevuelveNull() = runTest {
        coEvery {
            authApi.login(any())
        } throws httpException(401)

        assertNull(
            repo.iniciarSesion("ana@rincon.cl", "MalaClave")
        )
    }

    @Test
    fun iniciarSesionSinConexionUsaRespaldoLocalConHash() = runTest {
        coEvery {
            authApi.login(any())
        } throws IOException("Offline")

        val guardado = UsuarioEntity(
            1,
            "Ana",
            "ana@rincon.cl",
            Seguridad.hash("Clave123")
        )

        coEvery {
            usuarioDao.buscarPorCorreo("ana@rincon.cl")
        } returns guardado

        val ok = repo.iniciarSesion(
            "ana@rincon.cl",
            "Clave123"
        )

        val fallido = repo.iniciarSesion(
            "ana@rincon.cl",
            "Incorrecta"
        )

        assertEquals(guardado, ok)
        assertNull(fallido)
    }

    @Test
    fun registrarConServidorYSinConexion() = runTest {
        coEvery {
            authApi.registro(any())
        } returns UsuarioDto(
            9,
            "Luis",
            "12.345.678-5",
            "luis@rincon.cl",
            "Vendedor",
            "PERSONAL",
            1
        )

        assertTrue(
            repo.registrar(
                "Luis",
                "12.345.678-5",
                "luis@rincon.cl",
                "Vendedor",
                "Clave123",
                true,
                "PERSONAL",
                1
            )
        )

        coEvery {
            authApi.registro(any())
        } throws httpException(409)

        assertFalse(
            repo.registrar(
                "Luis",
                "12.345.678-5",
                "luis@rincon.cl",
                "Vendedor",
                "Clave123",
                true,
                "PERSONAL",
                1
            )
        )

        coEvery {
            authApi.registro(any())
        } throws IOException("Offline")

        coEvery {
            usuarioDao.insertar(any())
        } returns 10L

        assertTrue(
            repo.registrar(
                "Nuevo",
                "12.345.678-5",
                "nuevo@rincon.cl",
                "Vendedor",
                "Clave123",
                true,
                "PERSONAL",
                1
            )
        )
    }

    @Test
    fun ocuparYLiberarProbadorEnModoOffline() = runTest {
        val libre = ProbadorEntity(
            id = 3,
            numero = 1,
            ocupado = false,
            tiendaId = 1
        )

        coEvery {
            probadorDao.obtener(3)
        } returns libre

        coEvery {
            tiendasApi.ocupar(3)
        } throws IOException("Offline")

        repo.ocupar(3)

        coVerify {
            probadorDao.actualizar(match {
                it.id == 3 &&
                        it.ocupado &&
                        it.horaInicio != null
            })
        }

        val ocupado = libre.copy(
            ocupado = true,
            horaInicio = 5000L,
            nota = "Algo",
            fotoPath = "/a.jpg"
        )

        coEvery {
            probadorDao.obtener(3)
        } returns ocupado

        coEvery {
            tiendasApi.liberar(3)
        } throws IOException("Offline")

        repo.liberar(3)

        coVerify {
            probadorDao.actualizar(match {
                it.id == 3 &&
                        !it.ocupado &&
                        it.horaInicio == null &&
                        it.nota == "" &&
                        it.fotoPath == null
            })
        }
    }

    @Test
    fun noPermiteOcuparProbadorFueraDeServicioOffline() = runTest {
        val enReparacion = ProbadorEntity(
            id = 4,
            numero = 2,
            ocupado = false,
            estadoServicio = EstadoServicio.EN_REPARACION.name
        )

        coEvery {
            probadorDao.obtener(4)
        } returns enReparacion

        coEvery {
            tiendasApi.ocupar(4)
        } throws IOException("Offline")

        repo.ocupar(4)

        coVerify(exactly = 0) {
            probadorDao.actualizar(any())
        }
    }

    @Test
    fun crearTiendaYEliminarProbadorEnModoOffline() = runTest {
        coEvery {
            tiendasApi.crearTienda(any())
        } throws IOException("Offline")

        coEvery {
            tiendaDao.insertar(any())
        } returns 7L

        val creada = repo.crearTienda("Jumbo Maipú", 4)

        assertTrue(creada)

        coVerify {
            probadorDao.insertarTodos(match {
                it.size == 4 &&
                        it.all { p -> p.tiendaId == 7 }
            })
        }

        val ocupado = ProbadorEntity(
            id = 8,
            numero = 1,
            ocupado = true
        )

        coEvery {
            probadorDao.obtener(8)
        } returns ocupado

        coEvery {
            tiendasApi.eliminar(8)
        } throws IOException("Offline")

        assertFalse(repo.eliminarProbador(8))

        val libre = ocupado.copy(ocupado = false)

        coEvery {
            probadorDao.obtener(8)
        } returns libre

        assertTrue(repo.eliminarProbador(8))

        coVerify {
            probadorDao.eliminar(8)
        }
    }

    @Test
    fun cambiarEstadoServicioYFilaEnModoOffline() = runTest {
        val ocupado = ProbadorEntity(
            id = 1,
            numero = 1,
            ocupado = true
        )

        coEvery {
            probadorDao.obtener(1)
        } returns ocupado

        coEvery {
            tiendasApi.servicio(1, any())
        } throws IOException("Offline")

        assertFalse(
            repo.cambiarEstadoServicio(
                1,
                EstadoServicio.EN_REPARACION,
                "Puerta rota"
            )
        )

        val libre = ocupado.copy(ocupado = false)

        coEvery {
            probadorDao.obtener(1)
        } returns libre

        assertTrue(
            repo.cambiarEstadoServicio(
                1,
                EstadoServicio.EN_REPARACION,
                "Puerta rota"
            )
        )

        coEvery {
            tiendasApi.cambiarFila(1, any())
        } throws IOException("Offline")

        coEvery {
            filaDao.obtener(1)
        } returns FilaEntity(1, 1)

        repo.cambiarFila(1, -5)

        coVerify {
            filaDao.guardar(FilaEntity(1, 0))
        }
    }

    @Test
    fun observarConfiguracionYFilaEntreganValoresPorDefectoSiSonNull() = runTest {
        coEvery {
            configDao.observar(99)
        } returns flowOf(null)

        coEvery {
            filaDao.observar(99)
        } returns flowOf(null)

        assertEquals(
            15,
            repo.observarConfiguracion(99).first().tiempoLimiteMin
        )

        assertEquals(
            0,
            repo.observarFila(99).first().clientesEsperando
        )
    }

    @Test
    fun sembrarDatosSiVacioCreaTiendasProbadoresYUsuariosDemo() = runTest {
        coEvery {
            tiendaDao.contar()
        } returns 0

        coEvery {
            tiendaDao.obtenerTodas()
        } returns listOf(
            TiendaEntity(1, "Jumbo Chicureo"),
            TiendaEntity(2, "Jumbo Costanera"),
            TiendaEntity(3, "Jumbo Chamisero")
        )

        coEvery {
            probadorDao.contarPorTienda(any())
        } returns 0

        repo.sembrarDatosSiVacio()

        coVerify(exactly = 3) {
            tiendaDao.insertar(any())
        }

        coVerify(exactly = 3) {
            probadorDao.insertarTodos(any())
        }

        coVerify(exactly = 4) {
            usuarioDao.insertar(any())
        }
    }
}
