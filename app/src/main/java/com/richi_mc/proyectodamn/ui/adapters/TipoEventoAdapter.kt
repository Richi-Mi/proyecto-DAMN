package com.richi_mc.proyectodamn.ui.adapters

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.richi_mc.proyectodamn.databinding.ItemTipoEventoBinding

/** Renglón de un tipo de evento en Configuración, con botón para eliminarlo. */
class TipoEventoAdapter(
    private val alEliminar: (String) -> Unit,
) : ListAdapter<String, TipoEventoAdapter.ViewHolder>(TipoDiff) {

    class ViewHolder(val binding: ItemTipoEventoBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemTipoEventoBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val tipo = getItem(position)
        holder.binding.nombre.text = tipo
        holder.binding.botonEliminar.setOnClickListener { alEliminar(tipo) }
    }

    private object TipoDiff : DiffUtil.ItemCallback<String>() {
        override fun areItemsTheSame(anterior: String, nuevo: String) = anterior == nuevo
        override fun areContentsTheSame(anterior: String, nuevo: String) = anterior == nuevo
    }
}
