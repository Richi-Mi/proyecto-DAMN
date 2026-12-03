package com.richi_mc.proyectodamn.data

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.COL_CATEGORIA
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.COL_CONTACTO
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.COL_DESCRIPCION
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.COL_ESTATUS
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.COL_FECHA
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.COL_HORA
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.COL_ID
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.COL_LATITUD
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.COL_LONGITUD
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.COL_RECORDATORIO
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.COL_UBICACION
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.TABLA_EVENTOS
import com.richi_mc.proyectodamn.model.Estatus
import com.richi_mc.proyectodamn.model.Evento
import com.richi_mc.proyectodamn.model.Recordatorio
import com.richi_mc.proyectodamn.notificaciones.Recordatorios
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * Acceso a los eventos guardados en SQLite. Las funciones son bloqueantes:
 * llamarlas fuera del hilo principal (ver `enSegundoPlano` en `ui/Dialogos.kt`).
 * Al insertar, actualizar o eliminar también se programa o cancela el recordatorio del evento.
 */
class EventoRepositorio private constructor(context: Context) {

    private val contexto = context.applicationContext
    private val baseDatos = BaseDatos.obtener(contexto)

    fun insertar(evento: Evento): Long {
        val id = baseDatos.writableDatabase.insertOrThrow(TABLA_EVENTOS, null, evento.aValores())
        Recordatorios.programar(contexto, evento.copy(id = id))
        return id
    }

    fun actualizar(evento: Evento) {
        baseDatos.writableDatabase.update(
            TABLA_EVENTOS, evento.aValores(), "$COL_ID = ?", arrayOf(evento.id.toString())
        )
        Recordatorios.programar(contexto, evento)
    }

    fun eliminar(id: Long) {
        baseDatos.writableDatabase.delete(TABLA_EVENTOS, "$COL_ID = ?", arrayOf(id.toString()))
        Recordatorios.cancelar(contexto, id)
    }

    /** Evento con ese [id], o null si ya no existe. */
    fun obtener(id: Long): Evento? =
        buscar("$COL_ID = ?", arrayOf(id.toString())).firstOrNull()

    /** Eventos de [fecha] en adelante, ordenados por fecha y hora. */
    fun eventosDesde(fecha: LocalDate): List<Evento> =
        buscar("$COL_FECHA >= ?", arrayOf(fecha.toString()))

    fun eventosDelDia(fecha: LocalDate): List<Evento> = consultar(null, fecha, fecha)

    fun eventosEntre(desde: LocalDate, hasta: LocalDate): List<Evento> = consultar(null, desde, hasta)

    /**
     * Eventos entre [desde] y [hasta] (ambos incluidos), ordenados por fecha y hora.
     * [categoria] en null significa "todas las categorías".
     */
    fun consultar(categoria: String?, desde: LocalDate, hasta: LocalDate): List<Evento> {
        val condiciones = mutableListOf("$COL_FECHA BETWEEN ? AND ?")
        val argumentos = mutableListOf(desde.toString(), hasta.toString())
        if (categoria != null) {
            condiciones += "$COL_CATEGORIA = ?"
            argumentos += categoria
        }
        return buscar(condiciones.joinToString(" AND "), argumentos.toTypedArray())
    }

    private fun buscar(seleccion: String, argumentos: Array<String>): List<Evento> {
        baseDatos.readableDatabase.query(
            TABLA_EVENTOS, null, seleccion, argumentos, null, null, "$COL_FECHA, $COL_HORA",
        ).use { cursor ->
            val eventos = ArrayList<Evento>(cursor.count)
            while (cursor.moveToNext()) eventos += cursor.aEvento()
            return eventos
        }
    }

    private fun Evento.aValores() = ContentValues().apply {
        put(COL_CATEGORIA, categoria)
        put(COL_FECHA, fecha.toString())
        put(COL_HORA, hora.format(FORMATO_HORA))
        put(COL_DESCRIPCION, descripcion)
        put(COL_ESTATUS, estatus.name)
        put(COL_UBICACION, ubicacion)
        put(COL_CONTACTO, contacto)
        put(COL_RECORDATORIO, recordatorio.name)
        // Sin coordenadas (null) se guarda NULL.
        put(COL_LATITUD, latitud)
        put(COL_LONGITUD, longitud)
    }

    private fun Cursor.aEvento() = Evento(
        id = getLong(getColumnIndexOrThrow(COL_ID)),
        categoria = getString(getColumnIndexOrThrow(COL_CATEGORIA)),
        fecha = LocalDate.parse(getString(getColumnIndexOrThrow(COL_FECHA))),
        hora = LocalTime.parse(getString(getColumnIndexOrThrow(COL_HORA)), FORMATO_HORA),
        descripcion = getString(getColumnIndexOrThrow(COL_DESCRIPCION)),
        estatus = Estatus.valueOf(getString(getColumnIndexOrThrow(COL_ESTATUS))),
        ubicacion = getString(getColumnIndexOrThrow(COL_UBICACION)),
        contacto = getString(getColumnIndexOrThrow(COL_CONTACTO)),
        recordatorio = Recordatorio.valueOf(getString(getColumnIndexOrThrow(COL_RECORDATORIO))),
        latitud = decimalONulo(COL_LATITUD),
        longitud = decimalONulo(COL_LONGITUD),
    )

    private fun Cursor.decimalONulo(columna: String): Double? {
        val indice = getColumnIndexOrThrow(columna)
        return if (isNull(indice)) null else getDouble(indice)
    }

    companion object {
        private val FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm")

        // Solo guarda el contexto de la aplicación, que vive lo mismo que el proceso.
        @SuppressLint("StaticFieldLeak")
        @Volatile
        private var instancia: EventoRepositorio? = null

        fun obtener(context: Context): EventoRepositorio =
            instancia ?: synchronized(this) {
                instancia ?: EventoRepositorio(context).also { instancia = it }
            }
    }
}
