package com.richi_mc.proyectodamn.ui.mapa

import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.fragment.app.DialogFragment
import androidx.fragment.app.setFragmentResult
import androidx.lifecycle.lifecycleScope
import com.google.android.material.snackbar.Snackbar
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.databinding.DialogSelectorUbicacionBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker

/**
 * Mapa de OpenStreetMap (osmdroid) a pantalla completa con dos modos:
 * - Elegir: tocar el mapa (o buscar una dirección) coloca el marcador; "Usar esta ubicación"
 *   devuelve dirección y coordenadas con `setFragmentResult(CLAVE_UBICACION, ...)`.
 * - Ver: solo muestra el marcador del evento con su dirección.
 *
 * Abrirlo con `elegirUbicacion` / `verUbicacion` de `Mapa.kt`.
 */
class SelectorUbicacionDialog : DialogFragment(R.layout.dialog_selector_ubicacion) {

    private val modoVer: Boolean
        get() = requireArguments().getBoolean(ARG_VER)

    /** Punto marcado y su dirección (null mientras se busca o si aún no hay punto). */
    private var punto: GeoPoint? = null
    private var direccion: String? = null
    private var buscandoDireccion = false

    private var mapa: MapView? = null
    private var marcador: Marker? = null
    private var trabajo: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setStyle(STYLE_NORMAL, R.style.Organizador_DialogoPantallaCompleta)
        // osmdroid lee esta configuración al crear el MapView (al inflar el layout).
        configurarOsmdroid(requireContext().applicationContext)

        val origen = savedInstanceState ?: requireArguments()
        if (origen.containsKey(CLAVE_LATITUD) && origen.containsKey(CLAVE_LONGITUD)) {
            punto = GeoPoint(origen.getDouble(CLAVE_LATITUD), origen.getDouble(CLAVE_LONGITUD))
            direccion = origen.getString(CLAVE_DIRECCION)?.takeIf { it.isNotBlank() }
        }
        buscandoDireccion = savedInstanceState?.getBoolean(CLAVE_BUSCANDO) ?: false
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        punto?.let {
            outState.putDouble(CLAVE_LATITUD, it.latitude)
            outState.putDouble(CLAVE_LONGITUD, it.longitude)
        }
        outState.putString(CLAVE_DIRECCION, direccion)
        outState.putBoolean(CLAVE_BUSCANDO, buscandoDireccion)
        mapa?.let {
            outState.putDouble(CLAVE_CENTRO_LATITUD, it.mapCenter.latitude)
            outState.putDouble(CLAVE_CENTRO_LONGITUD, it.mapCenter.longitude)
            outState.putDouble(CLAVE_ZOOM, it.zoomLevelDouble)
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val binding = DialogSelectorUbicacionBinding.bind(view)

        // La ventana del diálogo puede dibujarse detrás de las barras del sistema y del teclado.
        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val margen = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                    WindowInsetsCompat.Type.displayCutout() or
                    WindowInsetsCompat.Type.ime()
            )
            v.setPadding(margen.left, margen.top, margen.right, margen.bottom)
            WindowInsetsCompat.CONSUMED
        }

        binding.barra.setTitle(if (modoVer) R.string.mapa_titulo_ver else R.string.mapa_titulo_elegir)

        val mapa = binding.mapa
        this.mapa = mapa
        mapa.setTileSource(TileSourceFactory.MAPNIK)
        mapa.setMultiTouchControls(true)
        mapa.isTilesScaledToDpi = true
        // Si ya hay punto se centra en él (al girar la pantalla el área visible cambia y el
        // centro anterior podía dejar el marcador fuera); si no, se conserva lo que se estaba viendo.
        val centro = punto
            ?: savedInstanceState
                ?.takeIf { it.containsKey(CLAVE_CENTRO_LATITUD) }
                ?.let { GeoPoint(it.getDouble(CLAVE_CENTRO_LATITUD), it.getDouble(CLAVE_CENTRO_LONGITUD)) }
            ?: CENTRO_ESCOM
        mapa.controller.setZoom(savedInstanceState?.getDouble(CLAVE_ZOOM, ZOOM) ?: ZOOM)
        mapa.controller.setCenter(centro)

        val marcador = Marker(mapa)
        marcador.icon = ContextCompat.getDrawable(requireContext(), R.drawable.ic_marcador_mapa)
        marcador.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        this.marcador = marcador

        binding.layoutBuscar.isVisible = !modoVer
        binding.botonCancelar.isVisible = !modoVer
        binding.botonUsar.isVisible = !modoVer
        binding.botonCerrar.isVisible = modoVer

        if (modoVer) {
            marcador.title = direccion ?: punto?.let { formatearCoordenadas(it.latitude, it.longitude) }
            // La burbuja necesita que el mapa ya tenga tamaño.
            mapa.addOnFirstLayoutListener { _, _, _, _, _ -> marcador.showInfoWindow() }
            binding.botonCerrar.setOnClickListener { dismiss() }
        } else {
            marcador.setInfoWindow(null)
            // En el índice 0 para que no tape los toques al marcador.
            mapa.overlays.add(0, MapEventsOverlay(object : MapEventsReceiver {
                override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                    marcar(binding, p, null)
                    return true
                }

                override fun longPressHelper(p: GeoPoint): Boolean = false
            }))

            // Sin coordenadas, propone como búsqueda el texto que ya estaba escrito.
            if (savedInstanceState == null && punto == null) {
                binding.campoBuscar.setText(requireArguments().getString(CLAVE_DIRECCION))
            }
            binding.campoBuscar.setOnEditorActionListener { _, accion, _ ->
                if (accion == EditorInfo.IME_ACTION_SEARCH) {
                    buscar(binding)
                    true
                } else {
                    false
                }
            }
            binding.layoutBuscar.setEndIconOnClickListener { buscar(binding) }

            binding.botonCancelar.setOnClickListener { dismiss() }
            binding.botonUsar.setOnClickListener { usar() }
        }

        mostrarPunto(binding)
        if (buscandoDireccion) punto?.let { buscarDireccion(binding, it) }
    }

    override fun onResume() {
        super.onResume()
        mapa?.onResume()
    }

    override fun onPause() {
        mapa?.onPause()
        super.onPause()
    }

    override fun onDestroyView() {
        mapa?.onDetach()
        mapa = null
        marcador = null
        super.onDestroyView()
    }

    /** Coloca (o mueve) el marcador; sin [direccionConocida] la busca con el Geocoder. */
    private fun marcar(binding: DialogSelectorUbicacionBinding, nuevo: GeoPoint, direccionConocida: String?) {
        trabajo?.cancel()
        punto = nuevo
        direccion = direccionConocida
        if (direccionConocida == null) {
            buscarDireccion(binding, nuevo)
        } else {
            buscandoDireccion = false
            mostrarPunto(binding)
        }
    }

    private fun buscarDireccion(binding: DialogSelectorUbicacionBinding, lugar: GeoPoint) {
        buscandoDireccion = true
        mostrarPunto(binding)
        val contexto = requireContext().applicationContext
        trabajo = viewLifecycleOwner.lifecycleScope.launch {
            direccion = direccionDe(contexto, lugar.latitude, lugar.longitude)
                ?: formatearCoordenadas(lugar.latitude, lugar.longitude)
            buscandoDireccion = false
            mostrarPunto(binding)
        }
    }

    /** Busca la dirección escrita, mueve el mapa y coloca ahí el marcador. */
    private fun buscar(binding: DialogSelectorUbicacionBinding) {
        val texto = binding.campoBuscar.text?.toString()?.trim().orEmpty()
        if (texto.isEmpty()) return
        dialog?.window?.let { WindowCompat.getInsetsController(it, binding.campoBuscar) }
            ?.hide(WindowInsetsCompat.Type.ime())

        trabajo?.cancel()
        binding.progreso.isVisible = true
        val contexto = requireContext().applicationContext
        trabajo = viewLifecycleOwner.lifecycleScope.launch {
            val lugar = buscarLugar(contexto, texto)
            if (lugar == null) {
                binding.progreso.isVisible = buscandoDireccion
                Snackbar.make(binding.root, R.string.mapa_sin_resultados, Snackbar.LENGTH_SHORT).show()
            } else {
                val encontrado = GeoPoint(lugar.latitude, lugar.longitude)
                trabajo = null // ya terminó; que marcar() no cancele esta corrutina
                marcar(binding, encontrado, lugar.texto() ?: texto)
                mapa?.controller?.apply {
                    setZoom(ZOOM)
                    animateTo(encontrado)
                }
            }
        }
    }

    /** Refleja en pantalla el punto marcado, su dirección y si se está buscando. */
    private fun mostrarPunto(binding: DialogSelectorUbicacionBinding) {
        val mapa = mapa ?: return
        val marcador = marcador ?: return
        val actual = punto
        binding.progreso.isVisible = buscandoDireccion
        if (actual == null) {
            mapa.overlays.remove(marcador)
            binding.direccion.setText(R.string.mapa_instrucciones)
            binding.botonUsar.isEnabled = false
        } else {
            marcador.position = actual
            if (marcador !in mapa.overlays) mapa.overlays.add(marcador)
            binding.direccion.text = if (buscandoDireccion) {
                getString(R.string.mapa_buscando)
            } else {
                direccion ?: formatearCoordenadas(actual.latitude, actual.longitude)
            }
            binding.botonUsar.isEnabled = true
        }
        mapa.invalidate()
    }

    /** Devuelve el punto elegido a quien abrió el selector. */
    private fun usar() {
        val elegido = punto ?: return
        val texto = direccion
            ?.takeUnless { buscandoDireccion }
            ?: formatearCoordenadas(elegido.latitude, elegido.longitude)
        setFragmentResult(
            CLAVE_UBICACION,
            bundleOf(
                CLAVE_DIRECCION to texto,
                CLAVE_LATITUD to elegido.latitude,
                CLAVE_LONGITUD to elegido.longitude,
            ),
        )
        dismiss()
    }

    companion object {
        private const val ARG_VER = "ver"
        private const val CLAVE_BUSCANDO = "buscando"
        private const val CLAVE_CENTRO_LATITUD = "centro_latitud"
        private const val CLAVE_CENTRO_LONGITUD = "centro_longitud"
        private const val CLAVE_ZOOM = "zoom"
        private const val ZOOM = 16.0

        /** Centro por defecto cuando el evento no tiene coordenadas: ESCOM, IPN. */
        private val CENTRO_ESCOM = GeoPoint(19.5046, -99.1468)

        internal fun crear(ver: Boolean, latitud: Double?, longitud: Double?, direccion: String) =
            SelectorUbicacionDialog().apply {
                arguments = bundleOf(ARG_VER to ver, CLAVE_DIRECCION to direccion).apply {
                    if (latitud != null && longitud != null) {
                        putDouble(CLAVE_LATITUD, latitud)
                        putDouble(CLAVE_LONGITUD, longitud)
                    }
                }
            }
    }
}
