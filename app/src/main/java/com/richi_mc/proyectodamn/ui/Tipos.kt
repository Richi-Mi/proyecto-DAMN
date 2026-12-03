package com.richi_mc.proyectodamn.ui

import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.richi_mc.proyectodamn.data.TipoEventoRepositorio
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Repositorio de tipos de evento (categorías) de la app. */
val Fragment.repositorioTipos: TipoEventoRepositorio
    get() = TipoEventoRepositorio.obtener(requireContext())

/**
 * Igual que [enSegundoPlano], pero sobre el repositorio de tipos de evento: ejecuta [trabajo]
 * en segundo plano y entrega el resultado a [alTerminar] en el hilo principal, solo si la vista
 * del fragment sigue viva.
 */
fun <T> Fragment.enSegundoPlanoTipos(
    trabajo: TipoEventoRepositorio.() -> T,
    alTerminar: (T) -> Unit = {},
) {
    val repo = repositorioTipos
    viewLifecycleOwner.lifecycleScope.launch {
        val resultado = withContext(Dispatchers.IO) { repo.trabajo() }
        alTerminar(resultado)
    }
}
