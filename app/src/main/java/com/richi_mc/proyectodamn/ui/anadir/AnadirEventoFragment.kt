package com.richi_mc.proyectodamn.ui.anadir

import android.content.ActivityNotFoundException
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.databinding.FragmentAnadirEventoBinding
import com.richi_mc.proyectodamn.databinding.ItemChipCategoriaBinding
import com.richi_mc.proyectodamn.model.Estatus
import com.richi_mc.proyectodamn.model.Evento
import com.richi_mc.proyectodamn.model.Recordatorio
import com.richi_mc.proyectodamn.ui.elegirFecha
import com.richi_mc.proyectodamn.ui.elegirHora
import com.richi_mc.proyectodamn.ui.enSegundoPlano
import com.richi_mc.proyectodamn.ui.enSegundoPlanoTipos
import com.richi_mc.proyectodamn.ui.formato
import com.richi_mc.proyectodamn.ui.formatoCorto
import com.richi_mc.proyectodamn.ui.mapa.elegirUbicacion
import com.richi_mc.proyectodamn.ui.mapa.escucharUbicacion
import com.richi_mc.proyectodamn.ui.nombreDeContacto
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit

class AnadirEventoFragment : Fragment(R.layout.fragment_anadir_evento) {

    private var fecha: LocalDate? = null
    private var hora: LocalTime? = null

    /** Nombre de la categoría marcada; se conserva al rotar o al volver a esta pantalla. */
    private var categoria: String? = null

    /**
     * Coordenadas elegidas en el mapa y la dirección que se escribió con ellas. Si el usuario
     * cambia el texto de la ubicación a mano, las coordenadas ya no corresponden y se descartan.
     */
    private var latitud: Double? = null
    private var longitud: Double? = null
    private var direccionMapa: String? = null

    /** Se asigna en onViewCreated; recibe el nombre del contacto elegido. */
    private var alElegirContacto: (String) -> Unit = {}

    // El selector de contactos concede acceso temporal al contacto elegido: no requiere READ_CONTACTS.
    private val selectorContacto = registerForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        uri?.let(::nombreDeContacto)?.let { alElegirContacto(it) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            fecha = LocalDate.now()
            hora = LocalTime.now().truncatedTo(ChronoUnit.HOURS).plusHours(1)
        } else {
            fecha = savedInstanceState.getString(CLAVE_FECHA)?.let(LocalDate::parse)
            hora = savedInstanceState.getString(CLAVE_HORA)?.let(LocalTime::parse)
            categoria = savedInstanceState.getString(CLAVE_CATEGORIA)
            if (savedInstanceState.containsKey(CLAVE_LATITUD)) {
                latitud = savedInstanceState.getDouble(CLAVE_LATITUD)
                longitud = savedInstanceState.getDouble(CLAVE_LONGITUD)
                direccionMapa = savedInstanceState.getString(CLAVE_DIRECCION_MAPA)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(CLAVE_FECHA, fecha?.toString())
        outState.putString(CLAVE_HORA, hora?.toString())
        outState.putString(CLAVE_CATEGORIA, categoria)
        val lat = latitud
        val lng = longitud
        if (lat != null && lng != null) {
            outState.putDouble(CLAVE_LATITUD, lat)
            outState.putDouble(CLAVE_LONGITUD, lng)
            outState.putString(CLAVE_DIRECCION_MAPA, direccionMapa)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = FragmentAnadirEventoBinding.bind(view)

        binding.grupoCategoria.setOnCheckedStateChangeListener { grupo, ids ->
            categoria = ids.firstOrNull()?.let { grupo.findViewById<Chip>(it)?.text?.toString() }
        }
        enSegundoPlanoTipos({ tipos() }) { mostrarCategorias(binding, it) }

        // false: sin filtrar, para que el menú siga mostrando los tres estatus.
        if (binding.campoEstatus.text.isNullOrEmpty()) {
            binding.campoEstatus.setText(getString(R.string.estatus_pendiente), false)
        }

        fun mostrarFechaHora() {
            binding.campoFecha.setText(fecha?.formatoCorto())
            binding.campoHora.setText(hora?.formato())
        }
        mostrarFechaHora()

        binding.campoFecha.setOnClickListener {
            elegirFecha(fecha) {
                fecha = it
                binding.layoutFecha.error = null
                mostrarFechaHora()
            }
        }
        binding.campoHora.setOnClickListener {
            elegirHora(hora) {
                hora = it
                binding.layoutHora.error = null
                mostrarFechaHora()
            }
        }

        alElegirContacto = { binding.campoContacto.setText(it) }
        val abrirContactos = View.OnClickListener {
            try {
                selectorContacto.launch(null)
            } catch (_: ActivityNotFoundException) {
                Snackbar.make(binding.root, R.string.sin_app_contactos, Snackbar.LENGTH_SHORT).show()
            }
        }
        binding.botonContacto.setOnClickListener(abrirContactos)
        binding.campoContacto.setOnClickListener(abrirContactos)

        escucharUbicacion { direccion, lat, lng ->
            latitud = lat
            longitud = lng
            direccionMapa = direccion
            binding.campoUbicacion.setText(direccion)
        }
        binding.botonMapa.setOnClickListener {
            elegirUbicacion(latitud, longitud, binding.campoUbicacion.text?.toString().orEmpty())
        }
        // Al restaurar el estado el texto vuelve igual y las coordenadas se conservan.
        binding.campoUbicacion.doAfterTextChanged { texto ->
            if (texto?.toString() != direccionMapa) {
                latitud = null
                longitud = null
                direccionMapa = null
            }
        }

        binding.campoDescripcion.doAfterTextChanged { binding.layoutDescripcion.error = null }

        binding.botonGuardar.setOnClickListener { guardar(binding) }
    }

    /** Crea un chip por tipo de evento y marca el elegido antes (o el primero). */
    private fun mostrarCategorias(binding: FragmentAnadirEventoBinding, tipos: List<String>) {
        val grupo = binding.grupoCategoria
        val elegida = tipos.firstOrNull { it == categoria } ?: tipos.firstOrNull()
        grupo.removeAllViews()
        for (tipo in tipos) {
            val chip = ItemChipCategoriaBinding.inflate(layoutInflater, grupo, false).root
            chip.id = View.generateViewId()
            chip.text = tipo
            grupo.addView(chip)
            if (tipo == elegida) grupo.check(chip.id)
        }
    }

    private fun guardar(binding: FragmentAnadirEventoBinding) {
        val descripcion = binding.campoDescripcion.text?.toString()?.trim().orEmpty()
        val fechaElegida = fecha
        val horaElegida = hora

        binding.layoutDescripcion.error =
            if (descripcion.isEmpty()) getString(R.string.error_descripcion) else null
        binding.layoutFecha.error = if (fechaElegida == null) getString(R.string.error_fecha) else null
        binding.layoutHora.error = if (horaElegida == null) getString(R.string.error_hora) else null
        if (descripcion.isEmpty() || fechaElegida == null || horaElegida == null) return

        val categoria = binding.grupoCategoria.findViewById<Chip>(binding.grupoCategoria.checkedChipId)
            ?.text?.toString() ?: getString(R.string.categoria_otro)

        val etiquetasEstatus = resources.getStringArray(R.array.estatus_evento)
        val estatus = Estatus.entries
            .getOrNull(etiquetasEstatus.indexOf(binding.campoEstatus.text.toString()))
            ?: Estatus.PENDIENTE

        val recordatorio = when (binding.grupoRecordatorio.checkedRadioButtonId) {
            R.id.recordatorio_diez_minutos -> Recordatorio.DIEZ_MINUTOS
            R.id.recordatorio_un_dia -> Recordatorio.UN_DIA
            R.id.recordatorio_sin -> Recordatorio.SIN_RECORDATORIO
            else -> Recordatorio.AL_MOMENTO
        }

        val evento = Evento(
            categoria = categoria,
            fecha = fechaElegida,
            hora = horaElegida,
            descripcion = descripcion,
            estatus = estatus,
            ubicacion = binding.campoUbicacion.text?.toString()?.trim().orEmpty(),
            contacto = binding.campoContacto.text?.toString()?.trim().orEmpty(),
            recordatorio = recordatorio,
            latitud = latitud,
            longitud = longitud,
        )

        binding.botonGuardar.isEnabled = false
        enSegundoPlano({ runCatching { insertar(evento) } }) { resultado ->
            if (resultado.isSuccess) {
                Toast.makeText(requireContext(), R.string.evento_guardado, Toast.LENGTH_SHORT).show()
                val nav = findNavController()
                if (!nav.popBackStack(R.id.inicioFragment, false)) nav.navigate(R.id.inicioFragment)
            } else {
                binding.botonGuardar.isEnabled = true
                Snackbar.make(binding.root, R.string.error_guardar, Snackbar.LENGTH_LONG).show()
            }
        }
    }

    private companion object {
        const val CLAVE_FECHA = "fecha"
        const val CLAVE_HORA = "hora"
        const val CLAVE_CATEGORIA = "categoria"
        const val CLAVE_LATITUD = "latitud"
        const val CLAVE_LONGITUD = "longitud"
        const val CLAVE_DIRECCION_MAPA = "direccion_mapa"
    }
}
