package com.richi_mc.proyectodamn

import com.richi_mc.proyectodamn.model.Respaldo
import com.richi_mc.proyectodamn.ui.respaldo.formatoTamano
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class RespaldoTest {

    @Test
    fun nombreSugerido_llevaFechaYHora() {
        val fecha = LocalDateTime.of(2026, 12, 3, 9, 5, 42)
        assertEquals("organizador_respaldo_2026-12-03_0905.db", Respaldo.nombreSugerido(fecha))
    }

    @Test
    fun fechaDeNombre_idaYVuelta() {
        val fecha = LocalDateTime.of(2027, 1, 31, 23, 59)
        assertEquals(fecha, Respaldo.fechaDeNombre(Respaldo.nombreSugerido(fecha)))
    }

    @Test
    fun fechaDeNombre_toleraSufijoDelProveedor() {
        assertEquals(
            LocalDateTime.of(2026, 12, 3, 9, 5),
            Respaldo.fechaDeNombre("organizador_respaldo_2026-12-03_0905 (1).db"),
        )
    }

    @Test
    fun fechaDeNombre_nombresAjenos() {
        assertNull(Respaldo.fechaDeNombre("respaldo.db"))
        assertNull(Respaldo.fechaDeNombre("organizador_respaldo_.db"))
        assertNull(Respaldo.fechaDeNombre("organizador_respaldo_2026-13-03_0905.db"))
        assertNull(Respaldo.fechaDeNombre("organizador_respaldo_ayer.db"))
    }

    @Test
    fun formatoTamano_unidades() {
        assertEquals("0 B", 0L.formatoTamano())
        assertEquals("512 B", 512L.formatoTamano())
        assertEquals("1 KB", 1024L.formatoTamano())
        assertEquals("1.5 KB", 1536L.formatoTamano())
        assertEquals("20 KB", 20_480L.formatoTamano())
        assertEquals("2.5 MB", (2.5 * 1024 * 1024).toLong().formatoTamano())
    }

    @Test
    fun formatoTamano_sinSeparadorDeMiles() {
        // 1023.96 KB se redondea a 1024 sin escribir "1,024".
        assertEquals("1024 KB", (1024L * 1024 - 40).formatoTamano())
    }
}
