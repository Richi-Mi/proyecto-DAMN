package com.richi_mc.proyectodamn.ui.respaldo

import java.text.NumberFormat
import java.util.Locale

private const val KB = 1024.0

/** Tamaño de archivo legible en es-MX: "512 B", "4 KB", "1.5 KB", "2.5 MB". */
fun Long.formatoTamano(): String {
    if (this < KB) return "$this B"
    val numero = NumberFormat.getNumberInstance(Locale.forLanguageTag("es-MX")).apply {
        maximumFractionDigits = 1
        isGroupingUsed = false
    }
    val kb = this / KB
    return if (kb < KB) "${numero.format(kb)} KB" else "${numero.format(kb / KB)} MB"
}
