package com.richi_mc.proyectodamn.ui.restaurar

import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.data.HistorialRespaldos
import com.richi_mc.proyectodamn.data.Respaldos
import com.richi_mc.proyectodamn.databinding.FragmentRestaurarBinding
import com.richi_mc.proyectodamn.model.Respaldo
import com.richi_mc.proyectodamn.ui.adapters.RespaldoAdapter
import com.richi_mc.proyectodamn.ui.formatoCorto
import com.richi_mc.proyectodamn.ui.respaldo.mensajeDeError
import com.richi_mc.proyectodamn.ui.respaldo.tareaRespaldo

/**
 * Reemplaza la base de datos por un respaldo: uno hecho en este teléfono (historial) o uno
 * que el usuario busque con el selector de archivos (Google Drive, Dropbox o el teléfono).
 */
class RestaurarFragment : Fragment(R.layout.fragment_restaurar) {

    /** Respaldos del historial de este teléfono, el más reciente primero. */
    private var historial: List<Respaldo> = emptyList()

    /** Respaldos encontrados con el selector en esta visita; no se guardan en el historial. */
    private val encontrados = mutableListOf<Respaldo>()

    private val abrirDocumento = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) agregarEncontrado(uri) }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentRestaurarBinding.bind(view)
        binding.listaRespaldos.adapter = RespaldoAdapter { seleccionado ->
            binding.botonRestaurar.isEnabled = seleccionado != null && !binding.progreso.isVisible
        }
        cargarHistorial(binding)

        binding.botonBuscar.setOnClickListener {
            try {
                // Cualquier tipo: cada proveedor etiqueta distinto los archivos .db; se valida al leerlo.
                abrirDocumento.launch(arrayOf("*/*"))
            } catch (e: ActivityNotFoundException) {
                avisar(binding, getString(R.string.sin_app_archivos))
            }
        }
        binding.botonRestaurar.setOnClickListener { confirmar(binding) }
    }

    private fun adapterDe(binding: FragmentRestaurarBinding) =
        binding.listaRespaldos.adapter as RespaldoAdapter

    private fun cargarHistorial(binding: FragmentRestaurarBinding) {
        tareaRespaldo({ HistorialRespaldos.cargarConDisponibilidad(it) }) { resultado ->
            historial = resultado.getOrDefault(emptyList())
            mostrarLista(binding)
        }
    }

    private fun mostrarLista(binding: FragmentRestaurarBinding, preferido: String? = null) {
        val lista = (encontrados + historial).distinctBy { it.uri }
        adapterDe(binding).mostrar(lista, preferido)
        binding.listaRespaldos.isVisible = lista.isNotEmpty()
        binding.vacio.isVisible = lista.isEmpty()
    }

    /** Valida el archivo elegido con el selector y lo agrega, seleccionado, al inicio de la lista. */
    private fun agregarEncontrado(uri: Uri) {
        val binding = FragmentRestaurarBinding.bind(requireView())
        ocupado(binding, true)
        tareaRespaldo({ Respaldos.leer(it, uri) }) { resultado ->
            ocupado(binding, false)
            resultado
                .onSuccess { respaldo ->
                    encontrados.removeAll { it.uri == respaldo.uri }
                    encontrados.add(0, respaldo)
                    mostrarLista(binding, respaldo.uri)
                    avisar(binding, getString(R.string.restaurar_encontrado, respaldo.nombre))
                }
                .onFailure { avisar(binding, mensajeDeError(it, R.string.error_respaldo_leer)) }
        }
    }

    /** Vuelve a validar el respaldo elegido y pide confirmación con los totales reales. */
    private fun confirmar(binding: FragmentRestaurarBinding) {
        val respaldo = adapterDe(binding).seleccionado ?: return
        ocupado(binding, true)
        tareaRespaldo({ ctx ->
            Respaldos.leer(ctx, respaldo.uri.toUri()) to Respaldos.contarEventos(ctx)
        }) { resultado ->
            ocupado(binding, false)
            resultado
                .onSuccess { (leido, actuales) ->
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.restaurar_confirmar_titulo)
                        .setMessage(
                            getString(
                                R.string.restaurar_confirmar_mensaje,
                                numEventos(actuales),
                                numEventos(leido.totalEventos),
                                respaldo.fecha.toLocalDate().formatoCorto(),
                            )
                        )
                        .setNegativeButton(R.string.cancelar, null)
                        .setPositiveButton(R.string.restaurar) { _, _ -> restaurar(binding, respaldo) }
                        .show()
                }
                .onFailure {
                    avisar(binding, mensajeDeError(it, R.string.error_respaldo_leer))
                    cargarHistorial(binding)
                }
        }
    }

    private fun restaurar(binding: FragmentRestaurarBinding, respaldo: Respaldo) {
        ocupado(binding, true)
        tareaRespaldo({ Respaldos.restaurar(it, respaldo.uri.toUri()) }) { resultado ->
            ocupado(binding, false)
            resultado
                .onSuccess {
                    avisar(binding, getString(R.string.restaurar_exito, numEventos(it.totalEventos)))
                }
                .onFailure { avisar(binding, mensajeDeError(it, R.string.error_respaldo_restaurar)) }
        }
    }

    private fun numEventos(total: Int) =
        resources.getQuantityString(R.plurals.respaldo_num_eventos, total, total)

    private fun ocupado(binding: FragmentRestaurarBinding, ocupado: Boolean) {
        binding.progreso.isVisible = ocupado
        binding.botonBuscar.isEnabled = !ocupado
        binding.botonRestaurar.isEnabled = !ocupado && adapterDe(binding).seleccionado != null
    }

    private fun avisar(binding: FragmentRestaurarBinding, mensaje: String) {
        Snackbar.make(binding.root, mensaje, Snackbar.LENGTH_LONG).show()
    }
}
