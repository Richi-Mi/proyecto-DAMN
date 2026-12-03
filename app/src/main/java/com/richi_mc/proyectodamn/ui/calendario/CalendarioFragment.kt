package com.richi_mc.proyectodamn.ui.calendario

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.databinding.FragmentCalendarioBinding
import com.richi_mc.proyectodamn.ui.adapters.EventoAdapter
import com.richi_mc.proyectodamn.ui.enSegundoPlano
import com.richi_mc.proyectodamn.ui.formatoLargo
import com.richi_mc.proyectodamn.ui.mostrarDetalleEvento
import java.time.LocalDate

class CalendarioFragment : Fragment(R.layout.fragment_calendario) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentCalendarioBinding.bind(view)
        val adapter = EventoAdapter(alTocar = ::mostrarDetalleEvento)
        binding.listaEventos.adapter = adapter

        fun mostrarDia(fecha: LocalDate) {
            binding.tituloDia.text =
                getString(R.string.calendario_eventos_del_dia, fecha.formatoLargo().lowercase())
            enSegundoPlano({ eventosDelDia(fecha) }) { eventos ->
                binding.vacio.isVisible = eventos.isEmpty()
                adapter.submitList(eventos)
            }
        }

        binding.calendario.setOnDateChangeListener { _, anio, mes, dia ->
            // CalendarView cuenta los meses desde 0.
            mostrarDia(LocalDate.of(anio, mes + 1, dia))
        }
        mostrarDia(LocalDate.now())
    }
}
