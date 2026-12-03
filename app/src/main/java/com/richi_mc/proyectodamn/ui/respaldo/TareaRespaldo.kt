package com.richi_mc.proyectodamn.ui.respaldo

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.richi_mc.proyectodamn.data.ErrorRespaldo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Ejecuta [trabajo] (lectura o escritura de archivos y de la base de datos) en segundo plano
 * y entrega su resultado, o el error, a [alTerminar] en el hilo principal si la vista sigue viva.
 */
fun <T> Fragment.tareaRespaldo(trabajo: (Context) -> T, alTerminar: (Result<T>) -> Unit) {
    val contexto = requireContext().applicationContext
    viewLifecycleOwner.lifecycleScope.launch {
        val resultado = withContext(Dispatchers.IO) {
            try {
                Result.success(trabajo(contexto))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("Respaldos", "Falló la tarea de respaldo", e)
                Result.failure(e)
            }
        }
        alTerminar(resultado)
    }
}

/** Mensaje para el usuario: el de [ErrorRespaldo] o el genérico [generico]. */
fun Fragment.mensajeDeError(error: Throwable, @StringRes generico: Int): String =
    (error as? ErrorRespaldo)?.message ?: getString(generico)
