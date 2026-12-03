package com.richi_mc.proyectodamn.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.richi_mc.proyectodamn.R

/**
 * Base de datos SQLite local del organizador.
 * Las fechas se guardan en ISO (yyyy-MM-dd) y las horas como HH:mm para poder
 * compararlas y ordenarlas directamente como texto en SQL.
 *
 * Usar siempre [obtener]: una sola instancia en toda la app para que todos los repositorios
 * compartan la misma conexión.
 */
class BaseDatos private constructor(context: Context) : SQLiteOpenHelper(context, NOMBRE, null, VERSION) {

    /** Nombres de los tipos por defecto; se leen una vez para no guardar el Context (instancia única). */
    private val tiposPorDefecto: Array<String> =
        context.resources.getStringArray(R.array.categorias_evento)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLA_EVENTOS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_CATEGORIA TEXT NOT NULL,
                $COL_FECHA TEXT NOT NULL,
                $COL_HORA TEXT NOT NULL,
                $COL_DESCRIPCION TEXT NOT NULL,
                $COL_ESTATUS TEXT NOT NULL,
                $COL_UBICACION TEXT NOT NULL DEFAULT '',
                $COL_CONTACTO TEXT NOT NULL DEFAULT '',
                $COL_RECORDATORIO TEXT NOT NULL,
                $COL_LATITUD REAL,
                $COL_LONGITUD REAL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_eventos_fecha ON $TABLA_EVENTOS($COL_FECHA)")
        crearTablaTipos(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, versionAnterior: Int, versionNueva: Int) {
        // Versión 2: tipos de evento administrables desde Configuración.
        if (versionAnterior < 2) crearTablaTipos(db)
        // Versión 3: coordenadas de la ubicación elegida en el mapa (NULL si se escribió a mano).
        if (versionAnterior < 3) {
            db.execSQL("ALTER TABLE $TABLA_EVENTOS ADD COLUMN $COL_LATITUD REAL")
            db.execSQL("ALTER TABLE $TABLA_EVENTOS ADD COLUMN $COL_LONGITUD REAL")
        }
    }

    private fun crearTablaTipos(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLA_TIPOS (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_NOMBRE TEXT NOT NULL UNIQUE COLLATE NOCASE
            )
            """.trimIndent()
        )
        sembrarTipos(db)
    }

    /**
     * Inserta los tipos de evento por defecto (`R.array.categorias_evento`) en su orden.
     * Los que ya existan (sin importar mayúsculas) se omiten.
     */
    fun sembrarTipos(db: SQLiteDatabase) {
        for (nombre in tiposPorDefecto) {
            val valores = ContentValues().apply { put(COL_NOMBRE, nombre) }
            db.insertWithOnConflict(TABLA_TIPOS, null, valores, SQLiteDatabase.CONFLICT_IGNORE)
        }
    }

    companion object {
        const val NOMBRE = "organizador.db"
        const val VERSION = 3

        const val TABLA_EVENTOS = "eventos"
        const val COL_ID = "id"
        const val COL_CATEGORIA = "categoria"
        const val COL_FECHA = "fecha"
        const val COL_HORA = "hora"
        const val COL_DESCRIPCION = "descripcion"
        const val COL_ESTATUS = "estatus"
        const val COL_UBICACION = "ubicacion"
        const val COL_CONTACTO = "contacto"
        const val COL_RECORDATORIO = "recordatorio"
        const val COL_LATITUD = "latitud"
        const val COL_LONGITUD = "longitud"

        const val TABLA_TIPOS = "tipos_evento"
        const val COL_NOMBRE = "nombre"

        @Volatile
        private var instancia: BaseDatos? = null

        fun obtener(context: Context): BaseDatos =
            instancia ?: synchronized(this) {
                instancia ?: BaseDatos(context.applicationContext).also { instancia = it }
            }
    }
}
