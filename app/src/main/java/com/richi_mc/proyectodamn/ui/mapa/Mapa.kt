package com.richi_mc.proyectodamn.ui.mapa

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.model.Evento
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import java.io.File
import java.io.IOException
import java.util.Locale
import kotlin.coroutines.resume

/** Clave del Fragment Result API con la ubicación elegida en [SelectorUbicacionDialog]. */
internal const val CLAVE_UBICACION = "ubicacion_elegida"
internal const val CLAVE_DIRECCION = "direccion"
internal const val CLAVE_LATITUD = "latitud"
internal const val CLAVE_LONGITUD = "longitud"

private const val ETIQUETA_SELECTOR = "selector_ubicacion"

/**
 * Recibe la ubicación elegida en el mapa. Llamarla en `onViewCreated`: el listener queda ligado
 * a la vista, así que el resultado también llega si el selector se recreó al rotar.
 */
fun Fragment.escucharUbicacion(alElegir: (direccion: String, latitud: Double, longitud: Double) -> Unit) {
    childFragmentManager.setFragmentResultListener(CLAVE_UBICACION, viewLifecycleOwner) { _, datos ->
        alElegir(
            datos.getString(CLAVE_DIRECCION).orEmpty(),
            datos.getDouble(CLAVE_LATITUD),
            datos.getDouble(CLAVE_LONGITUD),
        )
    }
}

/**
 * Abre el mapa para elegir la ubicación. Parte de las coordenadas actuales si las hay;
 * si no, propone [direccion] (el texto escrito) como búsqueda. El resultado llega a [escucharUbicacion].
 */
fun Fragment.elegirUbicacion(latitud: Double?, longitud: Double?, direccion: String) {
    mostrarSelector(SelectorUbicacionDialog.crear(ver = false, latitud, longitud, direccion))
}

/**
 * Muestra en el mapa la ubicación del evento. Si solo tiene texto, primero lo busca con el
 * Geocoder; si no encuentra nada, avisa con un Toast.
 */
fun Fragment.verUbicacion(evento: Evento) {
    val latitud = evento.latitud
    val longitud = evento.longitud
    if (latitud != null && longitud != null) {
        mostrarSelector(SelectorUbicacionDialog.crear(ver = true, latitud, longitud, evento.ubicacion))
        return
    }
    if (evento.ubicacion.isBlank()) return

    val contexto = requireContext().applicationContext
    viewLifecycleOwner.lifecycleScope.launch {
        val lugar = buscarLugar(contexto, evento.ubicacion)
        if (lugar != null) {
            mostrarSelector(
                SelectorUbicacionDialog.crear(ver = true, lugar.latitude, lugar.longitude, evento.ubicacion)
            )
        } else {
            Toast.makeText(contexto, R.string.mapa_ubicacion_no_encontrada, Toast.LENGTH_SHORT).show()
        }
    }
}

private fun Fragment.mostrarSelector(dialogo: SelectorUbicacionDialog) {
    val fm = childFragmentManager
    // Evita abrirlo dos veces (doble toque) o después de guardar el estado.
    if (fm.isStateSaved || fm.findFragmentByTag(ETIQUETA_SELECTOR) != null) return
    dialogo.show(fm, ETIQUETA_SELECTOR)
}

/**
 * Configuración global de osmdroid; debe hacerse antes de crear un `MapView`.
 * Los mosaicos se guardan en la caché de la app (no requiere permisos de almacenamiento).
 */
internal fun configurarOsmdroid(contexto: Context) {
    val configuracion = Configuration.getInstance()
    configuracion.load(contexto, contexto.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
    // Los servidores de OpenStreetMap exigen un User-Agent que identifique a la app.
    configuracion.userAgentValue = contexto.packageName
    val base = File(contexto.cacheDir, "osmdroid")
    configuracion.osmdroidBasePath = base
    configuracion.osmdroidTileCache = File(base, "mosaicos")
}

/** "19.50460, -99.14680": se usa cuando no hay dirección legible para el punto. */
internal fun formatearCoordenadas(latitud: Double, longitud: Double): String =
    String.format(Locale.US, "%.5f, %.5f", latitud, longitud)

/** Texto legible de un resultado del Geocoder; null si no trae datos útiles. */
internal fun Address.texto(): String? =
    if (maxAddressLineIndex >= 0) {
        getAddressLine(0)
    } else {
        listOfNotNull(thoroughfare, subThoroughfare, locality).joinToString(", ").ifBlank { null }
    }

/** Dirección del punto (geocodificación inversa); null si no hay Geocoder o no encontró nada. */
internal suspend fun direccionDe(contexto: Context, latitud: Double, longitud: Double): String? {
    val geocoder = crearGeocoder(contexto) ?: return null
    val lugar = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        esperarGeocoder { geocoder.getFromLocation(latitud, longitud, 1, it) }
    } else {
        @Suppress("DEPRECATION")
        geocoderBloqueante { geocoder.getFromLocation(latitud, longitud, 1) }
    }
    return lugar?.texto()
}

/** Primer lugar que coincide con [texto]; null si no hay Geocoder o no encontró nada. */
internal suspend fun buscarLugar(contexto: Context, texto: String): Address? {
    val geocoder = crearGeocoder(contexto) ?: return null
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        esperarGeocoder { geocoder.getFromLocationName(texto, 1, it) }
    } else {
        @Suppress("DEPRECATION")
        geocoderBloqueante { geocoder.getFromLocationName(texto, 1) }
    }
}

private fun crearGeocoder(contexto: Context): Geocoder? =
    if (Geocoder.isPresent()) Geocoder(contexto, Locale.getDefault()) else null

/** API 33+: el Geocoder responde de forma asíncrona a un listener. */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private suspend fun esperarGeocoder(pedir: (Geocoder.GeocodeListener) -> Unit): Address? =
    suspendCancellableCoroutine { continuacion ->
        val listener = object : Geocoder.GeocodeListener {
            override fun onGeocode(direcciones: MutableList<Address>) {
                if (continuacion.isActive) continuacion.resume(direcciones.firstOrNull())
            }

            override fun onError(mensaje: String?) {
                if (continuacion.isActive) continuacion.resume(null)
            }
        }
        try {
            pedir(listener)
        } catch (_: IllegalArgumentException) {
            if (continuacion.isActive) continuacion.resume(null)
        }
    }

/** Abajo de API 33: la versión bloqueante, fuera del hilo principal. */
private suspend fun geocoderBloqueante(pedir: () -> List<Address>?): Address? =
    withContext(Dispatchers.IO) {
        try {
            pedir()?.firstOrNull()
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }
