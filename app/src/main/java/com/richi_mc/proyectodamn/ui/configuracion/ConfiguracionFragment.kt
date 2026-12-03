package com.richi_mc.proyectodamn.ui.configuracion

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.databinding.FragmentConfiguracionBinding
import com.richi_mc.proyectodamn.ui.adapters.TipoEventoAdapter
import com.richi_mc.proyectodamn.ui.enSegundoPlanoTipos

class ConfiguracionFragment : Fragment(R.layout.fragment_configuracion) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentConfiguracionBinding.bind(view)

        val adapter = TipoEventoAdapter { tipo -> confirmarEliminar(binding, tipo) }
        binding.listaTipos.adapter = adapter
        cargarTipos(binding)

        binding.campoNuevoTipo.doAfterTextChanged { binding.layoutNuevoTipo.error = null }
        binding.campoNuevoTipo.setOnEditorActionListener { _, accion, _ ->
            if (accion == EditorInfo.IME_ACTION_DONE) {
                agregar(binding)
                true
            } else {
                false
            }
        }
        binding.botonAgregar.setOnClickListener { agregar(binding) }
        binding.botonRestablecer.setOnClickListener { confirmarRestablecer(binding) }
    }

    private fun adapterDe(binding: FragmentConfiguracionBinding) =
        binding.listaTipos.adapter as TipoEventoAdapter

    private fun cargarTipos(binding: FragmentConfiguracionBinding) {
        enSegundoPlanoTipos({ tipos() }) { adapterDe(binding).submitList(it) }
    }

    private fun agregar(binding: FragmentConfiguracionBinding) {
        val nombre = binding.campoNuevoTipo.text?.toString()?.trim().orEmpty()
        if (nombre.isEmpty()) {
            binding.layoutNuevoTipo.error = getString(R.string.error_tipo_vacio)
            return
        }
        // La columna compara sin mayúsculas solo en ASCII; aquí también cubre acentos ("ó" / "Ó").
        if (adapterDe(binding).currentList.any { it.equals(nombre, ignoreCase = true) }) {
            binding.layoutNuevoTipo.error = getString(R.string.error_tipo_duplicado)
            return
        }

        binding.botonAgregar.isEnabled = false
        enSegundoPlanoTipos({ agregar(nombre) to tipos() }) { (agregado, tipos) ->
            binding.botonAgregar.isEnabled = true
            adapterDe(binding).submitList(tipos)
            if (agregado) {
                binding.campoNuevoTipo.text = null
                binding.layoutNuevoTipo.error = null
                avisar(binding, getString(R.string.tipo_agregado, nombre))
            } else {
                binding.layoutNuevoTipo.error = getString(R.string.error_tipo_duplicado)
            }
        }
    }

    private fun confirmarEliminar(binding: FragmentConfiguracionBinding, tipo: String) {
        if (adapterDe(binding).itemCount <= 1) {
            avisar(binding, getString(R.string.error_ultimo_tipo))
            return
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.eliminar_tipo)
            .setMessage(getString(R.string.eliminar_tipo_confirmacion, tipo))
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.eliminar) { _, _ ->
                enSegundoPlanoTipos({ eliminar(tipo); tipos() }) {
                    adapterDe(binding).submitList(it)
                    avisar(binding, getString(R.string.tipo_eliminado, tipo))
                }
            }
            .show()
    }

    private fun confirmarRestablecer(binding: FragmentConfiguracionBinding) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.restablecer_tipos)
            .setMessage(R.string.restablecer_tipos_confirmacion)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.restablecer) { _, _ ->
                enSegundoPlanoTipos({ restablecer(); tipos() }) {
                    adapterDe(binding).submitList(it)
                    binding.layoutNuevoTipo.error = null
                    avisar(binding, getString(R.string.tipos_restablecidos))
                }
            }
            .show()
    }

    private fun avisar(binding: FragmentConfiguracionBinding, mensaje: String) {
        Snackbar.make(binding.root, mensaje, Snackbar.LENGTH_SHORT).show()
    }
}
