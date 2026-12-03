package com.richi_mc.proyectodamn

import com.richi_mc.proyectodamn.ui.calendario.DIAS_CUADRICULA
import com.richi_mc.proyectodamn.ui.calendario.diasDeCuadricula
import com.richi_mc.proyectodamn.ui.calendario.diasDeSemana
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class MesTest {

    /** Revisa lo que debe cumplir cualquier cuadrícula y la devuelve. */
    private fun cuadriculaValida(mes: YearMonth, primerDiaSemana: DayOfWeek): List<LocalDate> {
        val dias = diasDeCuadricula(mes, primerDiaSemana)
        assertEquals(42, DIAS_CUADRICULA)
        assertEquals(DIAS_CUADRICULA, dias.size)
        dias.zipWithNext().forEach { (anterior, siguiente) ->
            assertEquals(anterior.plusDays(1), siguiente)
        }
        assertEquals(primerDiaSemana, dias.first().dayOfWeek)
        assertTrue(mes.atDay(1) in dias)
        assertTrue(mes.atEndOfMonth() in dias)
        // Nunca empieza una semana completa antes del día 1.
        assertTrue(dias.first() <= mes.atDay(1))
        assertTrue(dias.first().plusDays(7) > mes.atDay(1))
        return dias
    }

    @Test
    fun diciembre2026_empiezaEnDomingoAnterior() {
        // El 1 de diciembre de 2026 es martes.
        val dias = cuadriculaValida(YearMonth.of(2026, 12), DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 11, 29), dias.first())
        assertEquals(LocalDate.of(2027, 1, 9), dias.last())
    }

    @Test
    fun mesQueEmpiezaEnElPrimerDiaDeLaSemana() {
        // El 1 de noviembre de 2026 es domingo: la cuadrícula empieza justo en el día 1.
        val dias = cuadriculaValida(YearMonth.of(2026, 11), DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 11, 1), dias.first())
        assertEquals(LocalDate.of(2026, 12, 12), dias.last())
    }

    @Test
    fun febreroBisiesto() {
        // 2028 es bisiesto y el 1 de febrero es martes.
        val dias = cuadriculaValida(YearMonth.of(2028, 2), DayOfWeek.MONDAY)
        assertEquals(LocalDate.of(2028, 1, 31), dias.first())
        assertTrue(LocalDate.of(2028, 2, 29) in dias)
        assertEquals(LocalDate.of(2028, 3, 12), dias.last())
    }

    @Test
    fun mesDe31DiasQueEmpiezaEnSabado() {
        // Caso que ocupa las 6 semanas: 1 de mayo de 2027 es sábado.
        val dias = cuadriculaValida(YearMonth.of(2027, 5), DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2027, 4, 25), dias.first())
        assertEquals(LocalDate.of(2027, 6, 5), dias.last())
    }

    @Test
    fun cualquierMesYPrimerDia() {
        for (primerDia in DayOfWeek.entries) {
            for (mes in 1..12) cuadriculaValida(YearMonth.of(2026, mes), primerDia)
        }
    }

    @Test
    fun diasDeSemanaEmpiezanEnElPrimerDia() {
        assertEquals(
            listOf(
                DayOfWeek.SUNDAY, DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY,
            ),
            diasDeSemana(DayOfWeek.SUNDAY),
        )
    }
}
