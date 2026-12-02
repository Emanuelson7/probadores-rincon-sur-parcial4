package com.duoc.probadores.util

import com.duoc.probadores.domain.ReglasProbador
import com.duoc.probadores.domain.Validador
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class UtilidadesYSeguridadTest {

    @Test
    fun formatearTiempoConvierteSegundosAMinutosYSegundos() {
        assertEquals("00:00", formatearTiempo(0))
        assertEquals("02:05", formatearTiempo(125))
        assertEquals("15:00", formatearTiempo(900))
    }

    @Test
    fun segundosOcupadoCalculaDiferenciaYEvitaNegativos() {
        assertEquals(0L, ReglasProbador.segundosOcupado(null, 10_000L))
        assertEquals(0L, ReglasProbador.segundosOcupado(20_000L, 10_000L))
        assertEquals(120L, ReglasProbador.segundosOcupado(10_000L, 130_000L))
    }

    @Test
    fun hashSha256EsDeterministaYNoGuardaTextoPlano() {
        val hash1 = Seguridad.hash("Clave123")
        val hash2 = Seguridad.hash("Clave123")
        val hashDistinto = Seguridad.hash("OtraClave123")

        assertEquals(64, hash1.length)
        assertEquals(hash1, hash2)
        assertNotEquals("Clave123", hash1)
        assertNotEquals(hash1, hashDistinto)
    }

    @Test
    fun validadorNombreYNotaCubrenTodosLosCasosBorde() {
        assertNotNull(Validador.nombre(""))
        assertNotNull(Validador.nombre("Ab"))
        assertNull(Validador.nombre("Ana"))

        assertNotNull(Validador.nota(""))
        assertNotNull(Validador.nota("ABCD"))
        assertNotNull(Validador.nota("A".repeat(201)))
        assertNull(Validador.nota("Prenda olvidada en probador"))
    }
}
