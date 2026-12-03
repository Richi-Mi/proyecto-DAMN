package com.richi_mc.proyectodamn.notificaciones

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Las alarmas se pierden al reiniciar el teléfono o al actualizar la app, y quedan
 * desfasadas si cambia la hora o la zona horaria: en esos casos se vuelven a programar.
 */
class ReceptorArranque : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in ACCIONES) return
        val contexto = context.applicationContext
        enSegundoPlano { Recordatorios.reprogramarTodos(contexto) }
    }

    private companion object {
        val ACCIONES = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
        )
    }
}
