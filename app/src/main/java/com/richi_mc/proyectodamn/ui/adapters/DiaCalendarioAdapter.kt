package com.richi_mc.proyectodamn.ui.adapters

import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isInvisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.databinding.ItemDiaCalendarioBinding
import com.richi_mc.proyectodamn.ui.formatoCompleto
import java.time.LocalDate

/** Una celda de la cuadrícula del calendario. */
data class DiaCalendario(
    val fecha: LocalDate,
    /** false para los días del mes anterior o siguiente que completan las semanas. */
    val delMes: Boolean,
    val esHoy: Boolean,
    val seleccionado: Boolean,
    val tieneEventos: Boolean,
)

/** Cuadrícula mensual del calendario: número del día y un punto si tiene eventos. */
class DiaCalendarioAdapter(
    private val alTocar: (LocalDate) -> Unit,
) : ListAdapter<DiaCalendario, DiaCalendarioAdapter.ViewHolder>(DiaCalendarioDiff) {

    class ViewHolder(val binding: ItemDiaCalendarioBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ViewHolder(
        ItemDiaCalendarioBinding.inflate(LayoutInflater.from(parent.context), parent, false)
    )

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val dia = getItem(position)
        with(holder.binding) {
            val contexto = root.context
            numero.text = "%d".format(dia.fecha.dayOfMonth)
            numero.setBackgroundResource(
                when {
                    dia.seleccionado -> R.drawable.bg_dia_seleccionado
                    dia.esHoy -> R.drawable.bg_dia_hoy
                    else -> 0
                }
            )
            numero.setTextColor(
                ContextCompat.getColor(
                    contexto,
                    when {
                        dia.seleccionado -> R.color.md_on_primary
                        dia.esHoy -> R.color.md_primary
                        dia.delMes -> R.color.md_on_surface
                        else -> R.color.md_outline
                    }
                )
            )
            numero.setTypeface(null, if (dia.esHoy || dia.seleccionado) Typeface.BOLD else Typeface.NORMAL)
            punto.isInvisible = !dia.tieneEventos
            punto.alpha = if (dia.delMes) 1f else 0.5f

            root.isSelected = dia.seleccionado
            root.contentDescription = buildList {
                add(dia.fecha.formatoCompleto())
                if (dia.esHoy) add(contexto.getString(R.string.calendario_hoy))
                if (dia.tieneEventos) add(contexto.getString(R.string.calendario_tiene_eventos))
            }.joinToString(", ")
            root.setOnClickListener { alTocar(dia.fecha) }
        }
    }
}

object DiaCalendarioDiff : DiffUtil.ItemCallback<DiaCalendario>() {
    override fun areItemsTheSame(oldItem: DiaCalendario, newItem: DiaCalendario) =
        oldItem.fecha == newItem.fecha

    override fun areContentsTheSame(oldItem: DiaCalendario, newItem: DiaCalendario) = oldItem == newItem
}
