package com.richi_mc.proyectodamn

import com.richi_mc.proyectodamn.model.Estatus
import com.richi_mc.proyectodamn.model.Evento
import com.richi_mc.proyectodamn.model.Recordatorio
import com.richi_mc.proyectodamn.notificaciones.Recordatorios
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class RecordatoriosTest {

    private fun evento(recordatorio: Recordatorio, estatus: Estatus = Estatus.PENDIENTE) = Evento(
        id = 1,
        categoria = "Reunión",
        fecha = LocalDate.of(2026, 10, 27),
        hora = LocalTime.of(10, 5),
        descripcion = "Revisión del avance",
        estatus = estatus,
        ubicacion = "",
        contacto = "",
        recordatorio = recordatorio,
    )

    @Test
    fun alMomento_avisaALaHoraDelEvento() {
        assertEquals(
            LocalDateTime.of(2026, 10, 27, 10, 5),
            Recordatorios.momentoAviso(evento(Recordatorio.AL_MOMENTO)),
        )
    }

    @Test
    fun diezMinutos_avisaDiezMinutosAntes() {
        assertEquals(
            LocalDateTime.of(2026, 10, 27, 9, 55),
            Recordatorios.momentoAviso(evento(Recordatorio.DIEZ_MINUTOS)),
        )
    }

    @Test
    fun unDia_avisaElDiaAnteriorALaMismaHora() {
        assertEquals(
            LocalDateTime.of(2026, 10, 26, 10, 5),
            Recordatorios.momentoAviso(evento(Recordatorio.UN_DIA)),
        )
    }

    @Test
    fun sinRecordatorio_noAvisa() {
        assertNull(Recordatorios.momentoAviso(evento(Recordatorio.SIN_RECORDATORIO)))
    }

    @Test
    fun realizado_noAvisaAunqueTengaRecordatorio() {
        Recordatorio.entries.forEach {
            assertNull(Recordatorios.momentoAviso(evento(it, Estatus.REALIZADO)))
        }
    }

    @Test
    fun aplazado_siAvisa() {
        assertEquals(
            LocalDateTime.of(2026, 10, 27, 9, 55),
            Recordatorios.momentoAviso(evento(Recordatorio.DIEZ_MINUTOS, Estatus.APLAZADO)),
        )
    }
}
