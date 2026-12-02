package com.duoc.probadores.data.external

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class FeriadosApiTest {
    @Test fun seleccionaElFeriadoMasProximo() {
        val feriados = listOf(
            FeriadoDto("2027-09-18", "Independencia", "Independence Day"),
            FeriadoDto("2027-05-21", "Glorias Navales", "Navy Day"),
            FeriadoDto("2027-01-01", "Año Nuevo", "New Year's Day")
        )
        assertEquals("2027-05-21", proximoFeriado(feriados, LocalDate.parse("2027-02-01"))?.date)
    }

    @Test fun incluyeFeriadoDelDiaActual() {
        val feriado = FeriadoDto("2027-05-21", "Glorias Navales", "Navy Day")
        assertEquals(feriado, proximoFeriado(listOf(feriado), LocalDate.parse("2027-05-21")))
    }

    @Test fun devuelveNuloCuandoNoHayFeriadosFuturos() {
        val feriado = FeriadoDto("2027-01-01", "Año Nuevo", "New Year's Day")
        assertNull(proximoFeriado(listOf(feriado), LocalDate.parse("2027-02-01")))
    }
}
