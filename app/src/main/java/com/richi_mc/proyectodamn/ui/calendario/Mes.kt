package com.richi_mc.proyectodamn.ui.calendario

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale

/** Celdas de la cuadrícula mensual: siempre 6 semanas para que no cambie de alto. */
const val DIAS_CUADRICULA = 42

private val espanol: Locale = Locale.forLanguageTag("es-MX")
private val mesAnio = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", espanol)

/** Primer día de la semana en México (domingo). */
val PRIMER_DIA_SEMANA: DayOfWeek = WeekFields.of(espanol).firstDayOfWeek

/**
 * Los [DIAS_CUADRICULA] días que se dibujan para [mes]: empieza en el [primerDiaSemana]
 * anterior o igual al día 1 y sigue con días consecutivos, así que incluye días
 * del mes anterior y del siguiente.
 */
fun diasDeCuadricula(mes: YearMonth, primerDiaSemana: DayOfWeek): List<LocalDate> {
    val inicio = mes.atDay(1).with(TemporalAdjusters.previousOrSame(primerDiaSemana))
    return List(DIAS_CUADRICULA) { inicio.plusDays(it.toLong()) }
}

/** Los siete días de la semana en el orden de las columnas, empezando en [primerDiaSemana]. */
fun diasDeSemana(primerDiaSemana: DayOfWeek): List<DayOfWeek> =
    List(7) { primerDiaSemana.plus(it.toLong()) }

/** "D", "L", "M"... para el encabezado de la cuadrícula. */
fun DayOfWeek.inicial(): String = getDisplayName(TextStyle.NARROW, espanol)

/** "domingo", "lunes"... para accesibilidad. */
fun DayOfWeek.nombre(): String = getDisplayName(TextStyle.FULL, espanol)

/** "Diciembre de 2026" */
fun YearMonth.formatoTitulo(): String = format(mesAnio).replaceFirstChar { it.titlecase(espanol) }
