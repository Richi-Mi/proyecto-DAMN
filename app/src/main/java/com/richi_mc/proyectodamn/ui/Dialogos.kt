package com.richi_mc.proyectodamn.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.provider.ContactsContract
import android.text.format.DateFormat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.data.EventoRepositorio
import com.richi_mc.proyectodamn.databinding.BottomSheetDetalleEventoBinding
import com.richi_mc.proyectodamn.model.Evento
import com.richi_mc.proyectodamn.ui.mapa.verUbicacion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

/** Repositorio de eventos de la app. */
val Fragment.repositorio: EventoRepositorio
    get() = EventoRepositorio.obtener(requireContext())

/**
 * Ejecuta [trabajo] (acceso a la base de datos) en segundo plano y entrega el resultado
 * a [alTerminar] en el hilo principal, solo si la vista del fragment sigue viva.
 */
fun <T> Fragment.enSegundoPlano(trabajo: EventoRepositorio.() -> T, alTerminar: (T) -> Unit = {}) {
    val repo = repositorio
    viewLifecycleOwner.lifecycleScope.launch {
        val resultado = withContext(Dispatchers.IO) { repo.trabajo() }
        alTerminar(resultado)
    }
}

/** DatePickerDialog que parte de [inicial] y entrega la fecha elegida. */
fun Fragment.elegirFecha(inicial: LocalDate?, alElegir: (LocalDate) -> Unit) {
    val fecha = inicial ?: LocalDate.now()
    DatePickerDialog(
        requireContext(),
        // DatePicker cuenta los meses desde 0.
        { _, anio, mes, dia -> alElegir(LocalDate.of(anio, mes + 1, dia)) },
        fecha.year,
        fecha.monthValue - 1,
        fecha.dayOfMonth,
    ).show()
}

/** TimePickerDialog que parte de [inicial] y entrega la hora elegida. */
fun Fragment.elegirHora(inicial: LocalTime?, alElegir: (LocalTime) -> Unit) {
    val hora = inicial ?: LocalTime.now()
    TimePickerDialog(
        requireContext(),
        { _, h, m -> alElegir(LocalTime.of(h, m)) },
        hora.hour,
        hora.minute,
        DateFormat.is24HourFormat(requireContext()),
    ).show()
}

/** Nombre del contacto devuelto por el selector de contactos (PickContact). */
fun Fragment.nombreDeContacto(uri: Uri): String? =
    requireContext().contentResolver.query(
        uri, arrayOf(ContactsContract.Contacts.DISPLAY_NAME), null, null, null
    )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }

/** Hoja inferior con todos los datos del evento. */
fun Fragment.mostrarDetalleEvento(evento: Evento) {
    val dialogo = BottomSheetDialog(requireContext())
    val binding = BottomSheetDetalleEventoBinding.inflate(layoutInflater)
    binding.categoria.text = evento.categoria
    binding.estatus.mostrarEstatus(evento.estatus)
    binding.descripcion.text = evento.descripcion
    binding.fecha.text = evento.fecha.formatoCompleto()
    binding.hora.text = evento.hora.formato()
    binding.contacto.text = evento.contacto.ifBlank { getString(R.string.sin_dato) }
    binding.ubicacion.text = evento.ubicacion.ifBlank { getString(R.string.sin_dato) }
    binding.recordatorio.text =
        getString(R.string.evento_recordatorio, getString(evento.recordatorio.etiqueta))
    binding.botonCerrar.setOnClickListener { dialogo.dismiss() }
    binding.botonMapa.isVisible = evento.ubicacion.isNotBlank()
    binding.botonMapa.setOnClickListener { verUbicacion(evento) }
    dialogo.setContentView(binding.root)
    dialogo.show()
}
