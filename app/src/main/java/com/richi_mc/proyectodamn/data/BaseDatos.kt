package com.richi_mc.proyectodamn.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Base de datos SQLite local del organizador.
 * Las fechas se guardan en ISO (yyyy-MM-dd) y las horas como HH:mm para poder
 * compararlas y ordenarlas directamente como texto en SQL.
 */
class BaseDatos(context: Context) : SQLiteOpenHelper(context, NOMBRE, null, VERSION) {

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
                $COL_RECORDATORIO TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_eventos_fecha ON $TABLA_EVENTOS($COL_FECHA)")
    }

    override fun onUpgrade(db: SQLiteDatabase, versionAnterior: Int, versionNueva: Int) {
        // Versión 1: aún no hay migraciones.
    }

    companion object {
        const val NOMBRE = "organizador.db"
        const val VERSION = 1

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
    }
}
