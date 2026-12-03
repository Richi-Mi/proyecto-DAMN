package com.richi_mc.proyectodamn.model

import java.time.LocalDateTime

/**
 * Datos fijos para las pantallas que aún no están conectadas (respaldos en la nube).
 * Los eventos ya se guardan en SQLite (ver `data/EventoRepositorio.kt`).
 */
object DatosEjemplo {

    fun respaldos(): List<Respaldo> {
        val ahora = LocalDateTime.now().withSecond(0).withNano(0)
        return listOf(
            Respaldo(ahora.minusDays(2).withHour(18).withMinute(40), 7, "4 KB"),
            Respaldo(ahora.minusDays(9).withHour(21).withMinute(15), 5, "3 KB"),
            Respaldo(ahora.minusDays(23).withHour(8).withMinute(5), 2, "1 KB"),
        )
    }
}
