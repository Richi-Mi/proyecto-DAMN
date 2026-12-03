package com.richi_mc.proyectodamn.ui.calendario

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.TextViewCompat
import androidx.fragment.app.Fragment
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.databinding.FragmentCalendarioBinding
import com.richi_mc.proyectodamn.ui.adapters.DiaCalendario
import com.richi_mc.proyectodamn.ui.adapters.DiaCalendarioAdapter
import com.richi_mc.proyectodamn.ui.adapters.EventoAdapter
import com.richi_mc.proyectodamn.ui.enSegundoPlano
import com.richi_mc.proyectodamn.ui.formatoLargo
import com.richi_mc.proyectodamn.ui.mostrarDetalleEvento
import java.time.LocalDate
import java.time.YearMonth

class CalendarioFragment : Fragment(R.layout.fragment_calendario) {

    /** Mes que muestra la cuadrícula. */
    private lateinit var mes: YearMonth

    /** Día cuyos eventos se listan debajo de la cuadrícula. */
    private lateinit var seleccionado: LocalDate

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mes = savedInstanceState?.getString(CLAVE_MES)?.let(YearMonth::parse) ?: YearMonth.now()
        seleccionado = savedInstanceState?.getString(CLAVE_SELECCIONADO)?.let(LocalDate::parse)
            ?: LocalDate.now()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(CLAVE_MES, mes.toString())
        outState.putString(CLAVE_SELECCIONADO, seleccionado.toString())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentCalendarioBinding.bind(view)
        val adapterEventos = EventoAdapter(alTocar = ::mostrarDetalleEvento)
        binding.listaEventos.adapter = adapterEventos
        mostrarDiasDeSemana(binding.diasSemana)

        // Se asigna al final: su callback usa las funciones de abajo.
        lateinit var adapterDias: DiaCalendarioAdapter
        // Días de la cuadrícula actual que tienen al menos un evento.
        var fechasConEventos = emptySet<LocalDate>()

        fun pintarCuadricula() {
            val hoy = LocalDate.now()
            binding.tituloMes.text = mes.formatoTitulo()
            adapterDias.submitList(
                diasDeCuadricula(mes, PRIMER_DIA_SEMANA).map { fecha ->
                    DiaCalendario(
                        fecha = fecha,
                        delMes = YearMonth.from(fecha) == mes,
                        esHoy = fecha == hoy,
                        seleccionado = fecha == seleccionado,
                        tieneEventos = fecha in fechasConEventos,
                    )
                }
            )
        }

        fun mostrarMes() {
            // Se pinta de inmediato y los puntos se actualizan al terminar la consulta.
            pintarCuadricula()
            val consultado = mes
            val dias = diasDeCuadricula(consultado, PRIMER_DIA_SEMANA)
            enSegundoPlano({ eventosEntre(dias.first(), dias.last()) }) { eventos ->
                // Si ya se cambió de mes, este resultado es viejo.
                if (consultado != mes) return@enSegundoPlano
                fechasConEventos = eventos.mapTo(HashSet()) { it.fecha }
                pintarCuadricula()
            }
        }

        fun mostrarDia() {
            val fecha = seleccionado
            binding.tituloDia.text =
                getString(R.string.calendario_eventos_del_dia, fecha.formatoLargo().lowercase())
            enSegundoPlano({ eventosDelDia(fecha) }) { eventos ->
                if (fecha != seleccionado) return@enSegundoPlano
                binding.vacio.isVisible = eventos.isEmpty()
                adapterEventos.submitList(eventos)
            }
        }

        adapterDias = DiaCalendarioAdapter(alTocar = { fecha ->
            seleccionado = fecha
            val mesDelDia = YearMonth.from(fecha)
            if (mesDelDia != mes) {
                mes = mesDelDia
                mostrarMes()
            } else {
                pintarCuadricula()
            }
            mostrarDia()
        })
        binding.cuadricula.adapter = adapterDias
        // Sin animaciones: al cambiar de mes o de selección las celdas se actualizan al instante.
        binding.cuadricula.itemAnimator = null

        binding.botonMesAnterior.setOnClickListener {
            mes = mes.minusMonths(1)
            mostrarMes()
        }
        binding.botonMesSiguiente.setOnClickListener {
            mes = mes.plusMonths(1)
            mostrarMes()
        }

        mostrarMes()
        mostrarDia()
    }

    /** Llena la fila de encabezado con las iniciales de los días ("D", "L", "M"...). */
    private fun mostrarDiasDeSemana(fila: LinearLayout) {
        val color = ContextCompat.getColor(requireContext(), R.color.md_on_surface_variant)
        for (dia in diasDeSemana(PRIMER_DIA_SEMANA)) {
            val inicial = TextView(requireContext()).apply {
                TextViewCompat.setTextAppearance(
                    this, com.google.android.material.R.style.TextAppearance_Material3_LabelMedium
                )
                setTextColor(color)
                gravity = Gravity.CENTER
                text = dia.inicial()
                contentDescription = dia.nombre()
            }
            fila.addView(inicial, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
    }

    companion object {
        private const val CLAVE_MES = "mes"
        private const val CLAVE_SELECCIONADO = "seleccionado"
    }
}
