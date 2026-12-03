package com.richi_mc.proyectodamn.data

import android.content.ContentResolver
import android.content.Context
import android.database.DatabaseUtils
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteException
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.model.Respaldo
import com.richi_mc.proyectodamn.notificaciones.Recordatorios
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.OutputStream
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Error de respaldo o restauración con un mensaje listo para mostrarse al usuario. */
class ErrorRespaldo(mensaje: String, causa: Throwable? = null) : Exception(mensaje, causa)

/**
 * Respaldo y restauración de la base de datos completa (eventos y tipos de evento) en un
 * documento elegido con el selector de archivos del sistema: Google Drive, Dropbox o el teléfono.
 *
 * El respaldo es una copia del archivo SQLite, así que no depende de las columnas de cada
 * versión: un respaldo de una versión anterior se migra con `BaseDatos.onUpgrade` al reabrirse.
 *
 * Todas las funciones son bloqueantes: llamarlas fuera del hilo principal.
 */
object Respaldos {

    private val CABECERA_SQLITE = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)
    private val AUXILIARES = listOf("-wal", "-shm", "-journal")

    /** Copia la base de datos al documento [destino] (creado con `CreateDocument`). */
    fun crear(context: Context, destino: Uri): Respaldo {
        val ctx = context.applicationContext
        val baseDatos = BaseDatos.obtener(ctx)
        // La consulta también crea la base de datos si todavía no existía.
        val db = baseDatos.writableDatabase
        val eventos = DatabaseUtils.queryNumEntries(db, BaseDatos.TABLA_EVENTOS)
        // Pasar al archivo principal lo pendiente en el WAL (cerrar también lo hace); el helper
        // se reabre solo en el siguiente uso.
        db.rawQuery("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() }
        baseDatos.close()

        val fecha = LocalDateTime.now()
        val bytes = try {
            ctx.contentResolver.abrirEscritura(destino).use { salida ->
                ctx.getDatabasePath(BaseDatos.NOMBRE).inputStream().use { it.copyTo(salida) }
            }
        } catch (e: IOException) {
            borrarDocumento(ctx, destino)
            throw ErrorRespaldo(ctx.getString(R.string.error_respaldo_crear), e)
        } catch (e: SecurityException) {
            borrarDocumento(ctx, destino)
            throw ErrorRespaldo(ctx.getString(R.string.error_respaldo_crear), e)
        }
        return Respaldo(
            uri = destino.toString(),
            nombre = nombreVisible(ctx, destino) ?: Respaldo.nombreSugerido(fecha),
            fecha = fecha,
            totalEventos = eventos.toInt(),
            bytes = bytes,
        )
    }

    /** Valida el respaldo de [origen] y devuelve sus datos sin modificar nada. */
    fun leer(context: Context, origen: Uri): Respaldo {
        val (temporal, respaldo) = copiarYValidar(context.applicationContext, origen)
        borrarConAuxiliares(temporal)
        return respaldo
    }

    /**
     * Reemplaza la base de datos por el respaldo de [origen] (después de validarlo) y vuelve
     * a programar los recordatorios. Devuelve los datos del respaldo restaurado.
     */
    fun restaurar(context: Context, origen: Uri): Respaldo {
        val ctx = context.applicationContext
        val (temporal, respaldo) = copiarYValidar(ctx, origen)
        try {
            // Las alarmas usan el id del evento: hay que quitarlas antes de que cambien los ids.
            EventoRepositorio.obtener(ctx).eventosDesde(LocalDate.now())
                .forEach { Recordatorios.cancelar(ctx, it.id) }
            BaseDatos.obtener(ctx).close()

            val archivo = ctx.getDatabasePath(BaseDatos.NOMBRE)
            // Se copia junto a la base de datos y luego se renombra: si algo falla a la mitad,
            // la base de datos actual queda intacta.
            val nuevo = File(archivo.parentFile, archivo.name + ".restaurando")
            temporal.copyTo(nuevo, overwrite = true)
            AUXILIARES.forEach { File(archivo.path + it).delete() }
            if (!nuevo.renameTo(archivo)) {
                nuevo.delete()
                throw ErrorRespaldo(ctx.getString(R.string.error_respaldo_restaurar))
            }
        } catch (e: IOException) {
            throw ErrorRespaldo(ctx.getString(R.string.error_respaldo_restaurar), e)
        } finally {
            borrarConAuxiliares(temporal)
        }
        // Reabre la base de datos (y la migra con onUpgrade si el respaldo es de una versión anterior).
        Recordatorios.reprogramarTodos(ctx)
        return respaldo
    }

    /** Número de eventos guardados actualmente. */
    fun contarEventos(context: Context): Int =
        DatabaseUtils.queryNumEntries(
            BaseDatos.obtener(context).readableDatabase, BaseDatos.TABLA_EVENTOS
        ).toInt()

    /** Número de tipos de evento guardados actualmente. */
    fun contarTipos(context: Context): Int =
        DatabaseUtils.queryNumEntries(
            BaseDatos.obtener(context).readableDatabase, BaseDatos.TABLA_TIPOS
        ).toInt()

    /** Nombre visible del documento, o null si el proveedor no lo da. */
    fun nombreVisible(context: Context, uri: Uri): String? = try {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    } catch (e: SecurityException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    /**
     * Copia [origen] a un archivo temporal y comprueba que sea una base de datos del organizador
     * que esta versión de la app pueda abrir. Devuelve el temporal (lo borra quien lo llama).
     */
    private fun copiarYValidar(ctx: Context, origen: Uri): Pair<File, Respaldo> {
        val temporal = File.createTempFile("respaldo", ".db", ctx.cacheDir)
        try {
            val bytes = try {
                val entrada = ctx.contentResolver.openInputStream(origen)
                    ?: throw FileNotFoundException(origen.toString())
                entrada.use { temporal.outputStream().use { salida -> it.copyTo(salida) } }
            } catch (e: IOException) {
                throw ErrorRespaldo(ctx.getString(R.string.error_respaldo_leer), e)
            } catch (e: SecurityException) {
                throw ErrorRespaldo(ctx.getString(R.string.error_respaldo_leer), e)
            }
            if (!tieneCabeceraSqlite(temporal)) {
                throw ErrorRespaldo(ctx.getString(R.string.error_respaldo_invalido))
            }
            val eventos = contarEventosDeRespaldo(ctx, temporal)
            val nombre = nombreVisible(ctx, origen) ?: temporal.name
            val fecha = Respaldo.fechaDeNombre(nombre)
                ?: fechaModificacion(ctx, origen)
                ?: LocalDateTime.now()
            return temporal to Respaldo(origen.toString(), nombre, fecha, eventos, bytes)
        } catch (e: Exception) {
            borrarConAuxiliares(temporal)
            throw e
        }
    }

    /** Abre la copia temporal, revisa su estructura y versión, y cuenta sus eventos. */
    private fun contarEventosDeRespaldo(ctx: Context, archivo: File): Int {
        val invalido = ctx.getString(R.string.error_respaldo_invalido)
        try {
            // Se abre en escritura porque es una copia desechable: abrir en solo lectura un
            // archivo guardado en modo WAL puede fallar al no poder crear su archivo -shm.
            SQLiteDatabase.openDatabase(archivo.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
                if (DatabaseUtils.stringForQuery(db, "PRAGMA quick_check", null) != "ok") {
                    throw ErrorRespaldo(invalido)
                }
                val tablas = DatabaseUtils.longForQuery(
                    db,
                    "SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = ?",
                    arrayOf(BaseDatos.TABLA_EVENTOS),
                )
                // user_version lo pone SQLiteOpenHelper; 0 significa que no lo creó esta app.
                if (tablas == 0L || db.version < 1) throw ErrorRespaldo(invalido)
                if (db.version > BaseDatos.VERSION) {
                    throw ErrorRespaldo(ctx.getString(R.string.error_respaldo_version_nueva))
                }
                return DatabaseUtils.queryNumEntries(db, BaseDatos.TABLA_EVENTOS).toInt()
            }
        } catch (e: SQLiteException) {
            throw ErrorRespaldo(invalido, e)
        }
    }

    private fun tieneCabeceraSqlite(archivo: File): Boolean {
        if (archivo.length() < CABECERA_SQLITE.size) return false
        val leida = ByteArray(CABECERA_SQLITE.size)
        archivo.inputStream().use { entrada ->
            var total = 0
            while (total < leida.size) {
                val n = entrada.read(leida, total, leida.size - total)
                if (n < 0) return false
                total += n
            }
        }
        return leida.contentEquals(CABECERA_SQLITE)
    }

    /** Fecha de última modificación que reporta el proveedor de documentos, si la da. */
    private fun fechaModificacion(ctx: Context, uri: Uri): LocalDateTime? = try {
        ctx.contentResolver.query(
            uri, arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst() && !cursor.isNull(0) && cursor.getLong(0) > 0) {
                LocalDateTime.ofInstant(Instant.ofEpochMilli(cursor.getLong(0)), ZoneId.systemDefault())
            } else {
                null
            }
        }
    } catch (e: RuntimeException) {
        // Algunos proveedores no conocen la columna y lanzan IllegalArgumentException.
        null
    }

    /** Abre el documento truncándolo; si el proveedor no acepta "wt" se usa "w". */
    private fun ContentResolver.abrirEscritura(uri: Uri): OutputStream {
        val salida = try {
            openOutputStream(uri, "wt")
        } catch (e: IllegalArgumentException) {
            openOutputStream(uri, "w")
        } catch (e: FileNotFoundException) {
            openOutputStream(uri, "w")
        }
        return salida ?: throw FileNotFoundException(uri.toString())
    }

    /** Quita el documento a medio escribir para no dejar un respaldo vacío o incompleto. */
    private fun borrarDocumento(ctx: Context, uri: Uri) {
        try {
            DocumentsContract.deleteDocument(ctx.contentResolver, uri)
        } catch (e: Exception) {
            // El proveedor no permite borrarlo o ya no existe.
        }
    }

    private fun borrarConAuxiliares(archivo: File) {
        archivo.delete()
        AUXILIARES.forEach { File(archivo.path + it).delete() }
    }
}
