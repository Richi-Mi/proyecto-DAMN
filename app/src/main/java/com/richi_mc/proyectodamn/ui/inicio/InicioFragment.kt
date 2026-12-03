package com.richi_mc.proyectodamn.ui.inicio

import android.os.Bundle
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.databinding.FragmentInicioBinding
import com.richi_mc.proyectodamn.ui.adapters.EventoAdapter
import com.richi_mc.proyectodamn.ui.enSegundoPlano
import com.richi_mc.proyectodamn.ui.formatoLargo
import com.richi_mc.proyectodamn.ui.mostrarDetalleEvento
import java.time.LocalDate

class InicioFragment : Fragment(R.layout.fragment_inicio) {

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentInicioBinding.bind(view)

        val hoy = LocalDate.now()
        val primerDia = hoy.plusDays(1)
        val ultimoDia = hoy.plusDays(DIAS_PROXIMOS)
        binding.fechaHoy.text = hoy.formatoLargo()
        binding.rango.text = getString(
            R.string.inicio_rango,
            primerDia.formatoLargo().lowercase(),
            ultimoDia.formatoLargo().lowercase(),
        )

        val adapterHoy = EventoAdapter(alTocar = ::mostrarDetalleEvento)
        val adapterProximos = EventoAdapter(alTocar = ::mostrarDetalleEvento)
        binding.listaHoy.adapter = adapterHoy
        binding.listaProximos.adapter = adapterProximos

        enSegundoPlano({ eventosDelDia(hoy) to eventosEntre(primerDia, ultimoDia) }) { (deHoy, proximos) ->
            adapterHoy.submitList(deHoy)
            adapterProximos.submitList(proximos)
            binding.vacioHoy.isVisible = deHoy.isEmpty()
            binding.vacioProximos.isVisible = proximos.isEmpty()
        }
    }

    private companion object {
        /** Hoy más estos días forman los "próximos 5 días" del enunciado. */
        const val DIAS_PROXIMOS = 4L
    }
}
