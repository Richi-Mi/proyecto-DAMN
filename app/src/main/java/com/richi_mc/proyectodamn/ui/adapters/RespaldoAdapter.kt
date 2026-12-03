package com.richi_mc.proyectodamn.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.databinding.ItemRespaldoBinding
import com.richi_mc.proyectodamn.model.Respaldo
import com.richi_mc.proyectodamn.ui.formato
import com.richi_mc.proyectodamn.ui.respaldo.formatoTamano

/**
 * Respaldos disponibles en Restaurar, con selección única. Los que ya no se pueden leer
 * aparecen atenuados y no se pueden elegir.
 */
class RespaldoAdapter(
    private val alCambiarSeleccion: (Respaldo?) -> Unit,
) : ListAdapter<Respaldo, RespaldoAdapter.ViewHolder>(Diferencia) {

    class ViewHolder(val binding: ItemRespaldoBinding) : RecyclerView.ViewHolder(binding.root)

    private var uriSeleccionado: String? = null

    /** Respaldo elegido, o null si no hay ninguno disponible. */
    val seleccionado: Respaldo?
        get() = currentList.firstOrNull { it.uri == uriSeleccionado }

    /**
     * Muestra [lista] y selecciona [preferido] si está disponible; si no, conserva la selección
     * actual o elige el primero disponible (el más reciente).
     */
    fun mostrar(lista: List<Respaldo>, preferido: String? = null) {
        val anterior = uriSeleccionado
        uriSeleccionado = sequenceOf(preferido, anterior)
            .firstOrNull { uri -> uri != null && lista.any { it.uri == uri && it.disponible } }
            ?: lista.firstOrNull { it.disponible }?.uri
        submitList(lista) {
            // Los renglones iguales no se vuelven a pintar: refresca los que cambiaron de selección.
            refrescar(anterior)
            refrescar(uriSeleccionado)
            alCambiarSeleccion(seleccionado)
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemRespaldoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val respaldo = getItem(position)
        with(holder.binding) {
            val contexto = root.context
            fecha.text = respaldo.fecha.formato()
            detalle.text = if (respaldo.disponible) {
                contexto.getString(
                    R.string.respaldo_resumen,
                    contexto.resources.getQuantityString(
                        R.plurals.respaldo_num_eventos, respaldo.totalEventos, respaldo.totalEventos
                    ),
                    respaldo.bytes.formatoTamano(),
                )
            } else {
                contexto.getString(R.string.respaldo_no_disponible)
            }
            seleccion.isChecked = respaldo.uri == uriSeleccionado
            seleccion.isEnabled = respaldo.disponible
            root.isEnabled = respaldo.disponible
            root.alpha = if (respaldo.disponible) 1f else ALFA_NO_DISPONIBLE
            root.setOnClickListener { elegir(holder.bindingAdapterPosition) }
        }
    }

    private fun elegir(posicion: Int) {
        if (posicion == RecyclerView.NO_POSITION) return
        val respaldo = getItem(posicion)
        if (!respaldo.disponible || respaldo.uri == uriSeleccionado) return
        val anterior = uriSeleccionado
        uriSeleccionado = respaldo.uri
        refrescar(anterior)
        notifyItemChanged(posicion)
        alCambiarSeleccion(respaldo)
    }

    private fun refrescar(uri: String?) {
        val posicion = currentList.indexOfFirst { it.uri == uri }
        if (posicion >= 0) notifyItemChanged(posicion)
    }

    private object Diferencia : DiffUtil.ItemCallback<Respaldo>() {
        override fun areItemsTheSame(anterior: Respaldo, nuevo: Respaldo) = anterior.uri == nuevo.uri
        override fun areContentsTheSame(anterior: Respaldo, nuevo: Respaldo) = anterior == nuevo
    }

    private companion object {
        const val ALFA_NO_DISPONIBLE = 0.5f
    }
}
