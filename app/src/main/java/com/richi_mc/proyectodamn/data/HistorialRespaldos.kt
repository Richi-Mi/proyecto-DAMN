package com.richi_mc.proyectodamn.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.edit
import androidx.core.net.toUri
import com.richi_mc.proyectodamn.model.Respaldo
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.LocalDateTime

/**
 * Lista de los respaldos hechos en este teléfono. Se guarda en SharedPreferences y no en la
 * base de datos porque restaurar reemplaza la base de datos completa.
 */
object HistorialRespaldos {

    private const val ARCHIVO = "respaldos"
    private const val CLAVE = "historial"
    /** Android limita los permisos persistentes por app; con esto sobra. */
    private const val MAXIMO = 20

    private const val CAMPO_FECHA = "fecha"
    private const val CAMPO_URI = "uri"
    private const val CAMPO_NOMBRE = "nombre"
    private const val CAMPO_EVENTOS = "eventos"
    private const val CAMPO_BYTES = "bytes"

    /** Respaldos registrados, el más reciente primero. */
    @Synchronized
    fun cargar(context: Context): List<Respaldo> {
        val texto = preferencias(context).getString(CLAVE, null) ?: return emptyList()
        return try {
            val arreglo = JSONArray(texto)
            (0 until arreglo.length())
                .map { aRespaldo(arreglo.getJSONObject(it)) }
                .sortedByDescending { it.fecha }
        } catch (e: JSONException) {
            emptyList()
        } catch (e: RuntimeException) {
            // Fecha con formato inesperado: se descarta el historial dañado.
            emptyList()
        }
    }

    /** Respaldos registrados marcando cuáles ya no se pueden leer. Bloqueante. */
    fun cargarConDisponibilidad(context: Context): List<Respaldo> =
        cargar(context).map { it.copy(disponible = accesible(context, it.uri.toUri())) }

    fun ultimo(context: Context): Respaldo? = cargar(context).firstOrNull()

    /** Registra [respaldo] (reemplaza uno anterior con el mismo uri) y recorta la lista. */
    @Synchronized
    fun agregar(context: Context, respaldo: Respaldo) {
        val lista = listOf(respaldo) + cargar(context).filter { it.uri != respaldo.uri }
        val conservados = lista.take(MAXIMO)
        lista.drop(MAXIMO).forEach { liberarPermiso(context, it.uri.toUri()) }

        val arreglo = JSONArray()
        conservados.forEach { arreglo.put(aJson(it)) }
        preferencias(context).edit { putString(CLAVE, arreglo.toString()) }
    }

    /** True si la app conserva permiso para leer el documento y el proveedor aún lo reconoce. */
    fun accesible(context: Context, uri: Uri): Boolean {
        val resolver = context.contentResolver
        val conPermiso = resolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
        return conPermiso && Respaldos.nombreVisible(context, uri) != null
    }

    private fun liberarPermiso(context: Context, uri: Uri) {
        try {
            context.contentResolver.releasePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: SecurityException) {
            // Ya no se tenía el permiso.
        }
    }

    private fun preferencias(context: Context) =
        context.applicationContext.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    private fun aJson(respaldo: Respaldo) = JSONObject()
        .put(CAMPO_FECHA, respaldo.fecha.toString())
        .put(CAMPO_URI, respaldo.uri)
        .put(CAMPO_NOMBRE, respaldo.nombre)
        .put(CAMPO_EVENTOS, respaldo.totalEventos)
        .put(CAMPO_BYTES, respaldo.bytes)

    private fun aRespaldo(json: JSONObject) = Respaldo(
        uri = json.getString(CAMPO_URI),
        nombre = json.getString(CAMPO_NOMBRE),
        fecha = LocalDateTime.parse(json.getString(CAMPO_FECHA)),
        totalEventos = json.getInt(CAMPO_EVENTOS),
        bytes = json.getLong(CAMPO_BYTES),
    )
}
