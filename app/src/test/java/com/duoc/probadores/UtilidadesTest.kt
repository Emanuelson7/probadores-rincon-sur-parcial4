package com.duoc.probadores

import com.duoc.probadores.util.Seguridad
import com.duoc.probadores.util.formatearTiempo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class UtilidadesTest {

    @Test fun formateaSegundosComoMinutosYSegundos() {
        assertEquals("00:00", formatearTiempo(0))
        assertEquals("02:05", formatearTiempo(125))
        assertEquals("75:00", formatearTiempo(4500))
    }

    @Test fun hashSha256ConocidoYDeterministico() {
        // SHA-256("abc") es un valor de referencia estándar.
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Seguridad.hash("abc"))
        assertEquals(Seguridad.hash("Clave123"), Seguridad.hash("Clave123"))
        assertNotEquals(Seguridad.hash("Clave123"), Seguridad.hash("clave123"))
    }
}
