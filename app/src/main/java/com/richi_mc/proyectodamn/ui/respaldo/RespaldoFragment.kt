package com.richi_mc.proyectodamn.ui.respaldo

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.google.android.material.snackbar.Snackbar
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.data.HistorialRespaldos
import com.richi_mc.proyectodamn.data.Respaldos
import com.richi_mc.proyectodamn.databinding.FragmentRespaldoBinding
import com.richi_mc.proyectodamn.model.Respaldo
import com.richi_mc.proyectodamn.ui.formato
import java.time.LocalDateTime

/**
 * Guarda una copia de la base de datos en el documento que el usuario cree con el selector
 * de archivos del sistema (Google Drive, Dropbox o el teléfono).
 */
class RespaldoFragment : Fragment(R.layout.fragment_respaldo) {

    private val crearDocumento = registerForActivityResult(
        ActivityResultContracts.CreateDocument(TIPO_RESPALDO)
    ) { uri -> if (uri != null) respaldar(uri) }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentRespaldoBinding.bind(view)
        cargarEstado(binding)

        binding.botonRespaldar.setOnClickListener {
            try {
                crearDocumento.launch(Respaldo.nombreSugerido(LocalDateTime.now()))
            } catch (e: ActivityNotFoundException) {
                avisar(binding, getString(R.string.sin_app_archivos))
            }
        }
    }

    /** Último respaldo hecho en este teléfono y lo que contiene la base de datos ahora. */
    private fun cargarEstado(binding: FragmentRespaldoBinding) {
        tareaRespaldo({ ctx ->
            Triple(HistorialRespaldos.ultimo(ctx), Respaldos.contarEventos(ctx), Respaldos.contarTipos(ctx))
        }) { resultado ->
            val (ultimo, eventos, tipos) = resultado.getOrNull() ?: return@tareaRespaldo
            binding.ultimoRespaldo.text = if (ultimo == null) {
                getString(R.string.respaldo_sin_respaldos)
            } else {
                getString(
                    R.string.respaldo_resumen,
                    ultimo.fecha.formato(),
                    getString(R.string.respaldo_resumen, numEventos(ultimo.totalEventos), ultimo.bytes.formatoTamano()),
                )
            }
            binding.ultimoNombre.isVisible = ultimo != null
            binding.ultimoNombre.text = ultimo?.nombre
            binding.contenidoEventos.text = numEventos(eventos)
            binding.contenidoTipos.text =
                resources.getQuantityString(R.plurals.respaldo_num_tipos, tipos, tipos)
        }
    }

    private fun respaldar(uri: Uri) {
        val binding = FragmentRespaldoBinding.bind(requireView())
        // Permiso persistente para poder leer este respaldo después desde Restaurar datos.
        try {
            requireContext().contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: SecurityException) {
            // El proveedor no lo permite: el respaldo se guarda igual, pero habrá que buscarlo
            // con el selector para restaurarlo.
        }

        ocupado(binding, true)
        tareaRespaldo({ ctx ->
            Respaldos.crear(ctx, uri).also { HistorialRespaldos.agregar(ctx, it) }
        }) { resultado ->
            ocupado(binding, false)
            resultado
                .onSuccess {
                    cargarEstado(binding)
                    avisar(binding, getString(R.string.respaldo_exito, it.nombre))
                }
                .onFailure { avisar(binding, mensajeDeError(it, R.string.error_respaldo_crear)) }
        }
    }

    private fun numEventos(total: Int) =
        resources.getQuantityString(R.plurals.respaldo_num_eventos, total, total)

    private fun ocupado(binding: FragmentRespaldoBinding, ocupado: Boolean) {
        binding.botonRespaldar.isEnabled = !ocupado
        binding.progreso.isVisible = ocupado
    }

    private fun avisar(binding: FragmentRespaldoBinding, mensaje: String) {
        Snackbar.make(binding.root, mensaje, Snackbar.LENGTH_LONG).show()
    }

    private companion object {
        /** Tipo genérico: Drive y Dropbox aceptan cualquier archivo binario. */
        const val TIPO_RESPALDO = "application/octet-stream"
    }
}
