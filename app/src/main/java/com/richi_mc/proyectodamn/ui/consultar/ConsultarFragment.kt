package com.richi_mc.proyectodamn.ui.consultar

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.databinding.DialogModificarEventoBinding
import com.richi_mc.proyectodamn.databinding.FragmentConsultarBinding
import com.richi_mc.proyectodamn.model.Estatus
import com.richi_mc.proyectodamn.model.Evento
import com.richi_mc.proyectodamn.ui.adapters.EventoConsultaAdapter
import com.richi_mc.proyectodamn.ui.elegirFecha
import com.richi_mc.proyectodamn.ui.enSegundoPlano
import com.richi_mc.proyectodamn.ui.enSegundoPlanoTipos
import com.richi_mc.proyectodamn.ui.formatoCorto
import com.richi_mc.proyectodamn.ui.mapa.elegirUbicacion
import com.richi_mc.proyectodamn.ui.mapa.escucharUbicacion
import com.richi_mc.proyectodamn.ui.mapa.verUbicacion
import com.richi_mc.proyectodamn.ui.nombreDeContacto
import java.text.Normalizer
import java.time.LocalDate
import java.time.YearMonth

class ConsultarFragment : Fragment(R.layout.fragment_consultar) {

    /** Filtro de la última consulta ejecutada; se repite tras modificar o eliminar. */
    private data class Consulta(val categoria: String?, val desde: LocalDate, val hasta: LocalDate)

    private var binding: FragmentConsultarBinding? = null

    private var fechaDia: LocalDate = LocalDate.now()
    private var fechaInicial: LocalDate = LocalDate.now()
    private var fechaFinal: LocalDate = YearMonth.now().atEndOfMonth()
    private var consultaActual = Consulta(null, LocalDate.now(), LocalDate.now())
    private var resultados: List<Evento> = emptyList()

    /** Se asigna al abrir el diálogo de modificar; recibe el nombre del contacto elegido. */
    private var alElegirContacto: (String) -> Unit = {}

    /** Se asigna al abrir el diálogo de modificar; recibe la ubicación elegida en el mapa. */
    private var alElegirUbicacion: (String, Double, Double) -> Unit = { _, _, _ -> }

    private val selectorContacto = registerForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        uri?.let(::nombreDeContacto)?.let { alElegirContacto(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        savedInstanceState?.let { estado ->
            estado.getString(CLAVE_DIA)?.let { fechaDia = LocalDate.parse(it) }
            estado.getString(CLAVE_INICIAL)?.let { fechaInicial = LocalDate.parse(it) }
            estado.getString(CLAVE_FINAL)?.let { fechaFinal = LocalDate.parse(it) }
            val desde = estado.getString(CLAVE_DESDE)?.let(LocalDate::parse)
            val hasta = estado.getString(CLAVE_HASTA)?.let(LocalDate::parse)
            if (desde != null && hasta != null) {
                consultaActual = Consulta(estado.getString(CLAVE_CATEGORIA), desde, hasta)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(CLAVE_DIA, fechaDia.toString())
        outState.putString(CLAVE_INICIAL, fechaInicial.toString())
        outState.putString(CLAVE_FINAL, fechaFinal.toString())
        outState.putString(CLAVE_CATEGORIA, consultaActual.categoria)
        outState.putString(CLAVE_DESDE, consultaActual.desde.toString())
        outState.putString(CLAVE_HASTA, consultaActual.hasta.toString())
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentConsultarBinding.bind(view)
        this.binding = binding
        binding.listaResultados.adapter =
            EventoConsultaAdapter(alEditar = ::mostrarDialogoModificar, alVerMapa = ::verUbicacion)
        escucharUbicacion { direccion, latitud, longitud -> alElegirUbicacion(direccion, latitud, longitud) }

        if (savedInstanceState == null) llenarFiltrosPorDefecto(binding)
        mostrarFechas(binding)
        enSegundoPlanoTipos({ tipos() }) { mostrarCategorias(binding, it) }

        // Muestra solo los campos del tipo de consulta elegido.
        binding.grupoTipoConsulta.addOnButtonCheckedListener { _, id, marcado ->
            if (marcado) mostrarBloque(binding, id)
        }
        mostrarBloque(binding, binding.grupoTipoConsulta.checkedButtonId)

        binding.campoDia.setOnClickListener {
            elegirFecha(fechaDia) { fechaDia = it; mostrarFechas(binding) }
        }
        binding.campoFechaInicial.setOnClickListener {
            elegirFecha(fechaInicial) { fechaInicial = it; mostrarFechas(binding) }
        }
        binding.campoFechaFinal.setOnClickListener {
            elegirFecha(fechaFinal) { fechaFinal = it; mostrarFechas(binding) }
        }

        binding.botonConsultar.setOnClickListener { leerConsulta(binding)?.let(::ejecutar) }
        binding.botonLimpiar.setOnClickListener {
            llenarFiltrosPorDefecto(binding)
            mostrarFechas(binding)
            binding.campoBuscar.text = null
            leerConsulta(binding)?.let(::ejecutar)
        }
        binding.campoBuscar.doAfterTextChanged { mostrarResultados() }

        ejecutar(consultaActual)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        binding = null
    }

    private fun llenarFiltrosPorDefecto(binding: FragmentConsultarBinding) {
        val hoy = LocalDate.now()
        fechaDia = hoy
        fechaInicial = hoy
        fechaFinal = YearMonth.from(hoy).atEndOfMonth()
        binding.grupoTipoConsulta.check(R.id.consulta_dia)
        // false: sin filtrar, para que el menú siga mostrando todas las opciones.
        binding.campoCategoria.setText(getString(R.string.categoria_todas), false)
        binding.campoMes.setText(resources.getStringArray(R.array.meses)[hoy.monthValue - 1], false)
        binding.campoAnioMes.setText(hoy.year.toString())
        binding.campoAnio.setText(hoy.year.toString())
    }

    /** Opciones del filtro: "Todas las categorías" seguida de los tipos de evento guardados. */
    private fun mostrarCategorias(binding: FragmentConsultarBinding, tipos: List<String>) {
        val elegida = binding.campoCategoria.text.toString()
        val opciones = listOf(getString(R.string.categoria_todas)) + tipos
        binding.campoCategoria.setSimpleItems(opciones.toTypedArray())
        // Conserva la categoría elegida; false: sin filtrar, para que el menú muestre todas.
        binding.campoCategoria.setText(elegida.ifBlank { opciones.first() }, false)
    }

    private fun mostrarFechas(binding: FragmentConsultarBinding) {
        binding.campoDia.setText(fechaDia.formatoCorto())
        binding.campoFechaInicial.setText(fechaInicial.formatoCorto())
        binding.campoFechaFinal.setText(fechaFinal.formatoCorto())
    }

    private fun mostrarBloque(binding: FragmentConsultarBinding, id: Int) {
        binding.bloqueDia.isVisible = id == R.id.consulta_dia
        binding.bloqueRango.isVisible = id == R.id.consulta_rango
        binding.bloqueMes.isVisible = id == R.id.consulta_mes
        binding.bloqueAnio.isVisible = id == R.id.consulta_anio
    }

    /** Convierte los filtros de la pantalla en un rango de fechas; null si algún dato no es válido. */
    private fun leerConsulta(binding: FragmentConsultarBinding): Consulta? {
        val textoCategoria = binding.campoCategoria.text.toString()
        val categoria = textoCategoria.takeIf { it.isNotBlank() && it != getString(R.string.categoria_todas) }

        return when (binding.grupoTipoConsulta.checkedButtonId) {
            R.id.consulta_rango -> {
                if (fechaInicial.isAfter(fechaFinal)) {
                    avisar(binding, R.string.error_rango)
                    null
                } else {
                    Consulta(categoria, fechaInicial, fechaFinal)
                }
            }

            R.id.consulta_mes -> {
                val anio = leerAnio(binding.campoAnioMes.text?.toString())
                val mes = resources.getStringArray(R.array.meses)
                    .indexOf(binding.campoMes.text.toString()) + 1
                when {
                    anio == null -> { avisar(binding, R.string.error_anio); null }
                    mes == 0 -> { avisar(binding, R.string.error_mes); null }
                    else -> YearMonth.of(anio, mes).let {
                        Consulta(categoria, it.atDay(1), it.atEndOfMonth())
                    }
                }
            }

            R.id.consulta_anio -> {
                val anio = leerAnio(binding.campoAnio.text?.toString())
                if (anio == null) {
                    avisar(binding, R.string.error_anio)
                    null
                } else {
                    Consulta(categoria, LocalDate.of(anio, 1, 1), LocalDate.of(anio, 12, 31))
                }
            }

            else -> Consulta(categoria, fechaDia, fechaDia)
        }
    }

    private fun leerAnio(texto: String?): Int? =
        texto?.trim()?.takeIf { it.length == 4 }?.toIntOrNull()?.takeIf { it in 1000..9999 }

    private fun avisar(binding: FragmentConsultarBinding, mensaje: Int) {
        Snackbar.make(binding.root, mensaje, Snackbar.LENGTH_SHORT).show()
    }

    private fun ejecutar(consulta: Consulta) {
        consultaActual = consulta
        enSegundoPlano({ consultar(consulta.categoria, consulta.desde, consulta.hasta) }) {
            resultados = it
            mostrarResultados()
        }
    }

    /** Aplica la búsqueda de texto sobre los resultados de la consulta y actualiza la lista. */
    private fun mostrarResultados() {
        val binding = binding ?: return
        val busqueda = normalizar(binding.campoBuscar.text?.toString().orEmpty())
        val filtrados = if (busqueda.isEmpty()) {
            resultados
        } else {
            resultados.filter { evento ->
                listOf(evento.descripcion, evento.categoria, evento.contacto, evento.ubicacion)
                    .any { normalizar(it).contains(busqueda) }
            }
        }
        (binding.listaResultados.adapter as EventoConsultaAdapter).submitList(filtrados)
        binding.totalResultados.text = if (filtrados.isEmpty()) {
            getString(R.string.consulta_vacia)
        } else {
            resources.getQuantityString(R.plurals.resultados, filtrados.size, filtrados.size)
        }
    }

    /** Minúsculas y sin acentos, para que "reunion" encuentre "Reunión". */
    private fun normalizar(texto: String): String =
        Normalizer.normalize(texto.trim().lowercase(), Normalizer.Form.NFD)
            .replace(DIACRITICOS, "")

    private fun mostrarDialogoModificar(evento: Evento) {
        val dialogoBinding = DialogModificarEventoBinding.inflate(layoutInflater)
        dialogoBinding.subtitulo.text =
            getString(R.string.modificar_subtitulo, evento.categoria, evento.fecha.formatoCorto())
        dialogoBinding.grupoEstatus.check(
            when (evento.estatus) {
                Estatus.PENDIENTE -> R.id.estatus_pendiente
                Estatus.APLAZADO -> R.id.estatus_aplazado
                Estatus.REALIZADO -> R.id.estatus_realizado
            }
        )
        dialogoBinding.campoContacto.setText(evento.contacto)
        dialogoBinding.campoUbicacion.setText(evento.ubicacion)

        alElegirContacto = { dialogoBinding.campoContacto.setText(it) }
        val abrirContactos = {
            try {
                selectorContacto.launch(null)
            } catch (_: ActivityNotFoundException) {
                Toast.makeText(requireContext(), R.string.sin_app_contactos, Toast.LENGTH_SHORT).show()
            }
        }
        dialogoBinding.campoContacto.setOnClickListener { abrirContactos() }
        dialogoBinding.layoutContacto.setEndIconOnClickListener { abrirContactos() }
        // Las coordenadas guardadas valen mientras el texto siga siendo el que se eligió en el mapa.
        var latitud = evento.latitud
        var longitud = evento.longitud
        var direccionMapa: String? = evento.ubicacion.takeIf { latitud != null && longitud != null }
        alElegirUbicacion = { direccion, lat, lng ->
            latitud = lat
            longitud = lng
            direccionMapa = direccion
            dialogoBinding.campoUbicacion.setText(direccion)
        }
        dialogoBinding.campoUbicacion.doAfterTextChanged { texto ->
            if (texto?.toString() != direccionMapa) {
                latitud = null
                longitud = null
                direccionMapa = null
            }
        }
        dialogoBinding.layoutUbicacion.setEndIconOnClickListener {
            elegirUbicacion(latitud, longitud, dialogoBinding.campoUbicacion.text?.toString().orEmpty())
        }

        val dialogo = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.modificar_titulo)
            .setView(dialogoBinding.root)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.actualizar) { _, _ ->
                val actualizado = evento.copy(
                    estatus = when (dialogoBinding.grupoEstatus.checkedButtonId) {
                        R.id.estatus_aplazado -> Estatus.APLAZADO
                        R.id.estatus_realizado -> Estatus.REALIZADO
                        else -> Estatus.PENDIENTE
                    },
                    contacto = dialogoBinding.campoContacto.text?.toString()?.trim().orEmpty(),
                    ubicacion = dialogoBinding.campoUbicacion.text?.toString()?.trim().orEmpty(),
                    latitud = latitud,
                    longitud = longitud,
                )
                enSegundoPlano({ actualizar(actualizado) }) {
                    binding?.let { avisar(it, R.string.evento_actualizado) }
                    ejecutar(consultaActual)
                }
            }
            .show()

        dialogoBinding.botonEliminar.setOnClickListener {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.eliminar_evento)
                .setMessage(getString(R.string.eliminar_confirmacion, evento.descripcion))
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.eliminar) { _, _ ->
                    dialogo.dismiss()
                    enSegundoPlano({ eliminar(evento.id) }) {
                        binding?.let { avisar(it, R.string.evento_eliminado) }
                        ejecutar(consultaActual)
                    }
                }
                .show()
        }
    }

    private companion object {
        val DIACRITICOS = "\\p{M}+".toRegex()
        const val CLAVE_DIA = "dia"
        const val CLAVE_INICIAL = "inicial"
        const val CLAVE_FINAL = "final"
        const val CLAVE_CATEGORIA = "categoria"
        const val CLAVE_DESDE = "desde"
        const val CLAVE_HASTA = "hasta"
    }
}
