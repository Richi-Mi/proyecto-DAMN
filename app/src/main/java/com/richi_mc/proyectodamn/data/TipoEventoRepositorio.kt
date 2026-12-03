package com.richi_mc.proyectodamn.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.core.database.sqlite.transaction
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.COL_ID
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.COL_NOMBRE
import com.richi_mc.proyectodamn.data.BaseDatos.Companion.TABLA_TIPOS

/**
 * Acceso a los tipos de evento (categorías) administrados en Configuración.
 * Las funciones son bloqueantes: llamarlas fuera del hilo principal (ver `ui/Tipos.kt`).
 *
 * Los eventos guardan el nombre del tipo como texto, así que eliminar un tipo
 * no borra ni modifica los eventos que ya lo usan.
 */
class TipoEventoRepositorio private constructor(context: Context) {

    private val baseDatos = BaseDatos.obtener(context)

    /** Nombres de los tipos en el orden en que se agregaron. */
    fun tipos(): List<String> =
        baseDatos.readableDatabase.query(
            TABLA_TIPOS, arrayOf(COL_NOMBRE), null, null, null, null, COL_ID,
        ).use { cursor ->
            val tipos = ArrayList<String>(cursor.count)
            while (cursor.moveToNext()) tipos += cursor.getString(0)
            tipos
        }

    /** Agrega un tipo; false si ya existía uno con el mismo nombre (sin importar mayúsculas). */
    fun agregar(nombre: String): Boolean {
        val valores = ContentValues().apply { put(COL_NOMBRE, nombre.trim()) }
        return baseDatos.writableDatabase.insertWithOnConflict(
            TABLA_TIPOS, null, valores, SQLiteDatabase.CONFLICT_IGNORE
        ) != -1L
    }

    /** Elimina el tipo con ese nombre (la columna compara sin importar mayúsculas). */
    fun eliminar(nombre: String) {
        baseDatos.writableDatabase.delete(TABLA_TIPOS, "$COL_NOMBRE = ?", arrayOf(nombre))
    }

    /** Borra todos los tipos y vuelve a dejar solo los de por defecto. */
    fun restablecer() {
        baseDatos.writableDatabase.transaction {
            delete(TABLA_TIPOS, null, null)
            // Reinicia el autoincremento para que los ids (y el orden) vuelvan a empezar.
            delete("sqlite_sequence", "name = ?", arrayOf(TABLA_TIPOS))
            baseDatos.sembrarTipos(this)
        }
    }

    companion object {
        @Volatile
        private var instancia: TipoEventoRepositorio? = null

        fun obtener(context: Context): TipoEventoRepositorio =
            instancia ?: synchronized(this) {
                instancia ?: TipoEventoRepositorio(context).also { instancia = it }
            }
    }
}
