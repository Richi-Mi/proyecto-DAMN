package com.richi_mc.proyectodamn.model

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

/**
 * Un respaldo de la base de datos guardado con el selector de archivos del sistema
 * (Google Drive, Dropbox o el teléfono).
 *
 * @property uri uri del documento (content://) donde quedó el respaldo.
 * @property nombre nombre visible del archivo.
 * @property disponible false si ya no se puede leer (se borró o se perdió el permiso).
 */
data class Respaldo(
    val uri: String,
    val nombre: String,
    val fecha: LocalDateTime,
    val totalEventos: Int,
    val bytes: Long,
    val disponible: Boolean = true,
) {
    companion object {
        private const val PREFIJO = "organizador_respaldo_"
        private const val EXTENSION = ".db"
        private val formatoNombre = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")

        /** Nombre sugerido al crear un respaldo: "organizador_respaldo_2026-12-03_0905.db". */
        fun nombreSugerido(fecha: LocalDateTime): String =
            PREFIJO + fecha.format(formatoNombre) + EXTENSION

        /**
         * Fecha contenida en un nombre generado por [nombreSugerido], o null si el nombre no
         * sigue ese formato. Tolera sufijos que agregan los proveedores, como " (1)".
         */
        fun fechaDeNombre(nombre: String): LocalDateTime? {
            if (!nombre.startsWith(PREFIJO)) return null
            val texto = nombre.removePrefix(PREFIJO).take(LARGO_FECHA)
            return try {
                LocalDateTime.parse(texto, formatoNombre)
            } catch (e: DateTimeParseException) {
                null
            }
        }

        /** Largo de "yyyy-MM-dd_HHmm". */
        private const val LARGO_FECHA = 15
    }
}
