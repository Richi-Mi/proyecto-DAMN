package com.richi_mc.proyectodamn.notificaciones

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.data.EventoRepositorio
import com.richi_mc.proyectodamn.model.Estatus
import com.richi_mc.proyectodamn.model.Evento
import com.richi_mc.proyectodamn.model.Recordatorio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Programación de los recordatorios de eventos con AlarmManager.
 * Cada evento usa su id como requestCode de la alarma y como id de su notificación,
 * así que volver a programarlo reemplaza la alarma anterior.
 */
object Recordatorios {

    const val CANAL = "recordatorios"
    const val EXTRA_ID_EVENTO = "com.richi_mc.proyectodamn.extra.ID_EVENTO"
    private const val ACCION_RECORDATORIO = "com.richi_mc.proyectodamn.action.RECORDATORIO"

    /**
     * Momento en que debe sonar el recordatorio del evento, o null si no lleva aviso
     * (sin recordatorio o ya realizado). No depende de Android.
     */
    fun momentoAviso(evento: Evento): LocalDateTime? {
        if (evento.estatus == Estatus.REALIZADO) return null
        val inicio = LocalDateTime.of(evento.fecha, evento.hora)
        return when (evento.recordatorio) {
            Recordatorio.AL_MOMENTO -> inicio
            Recordatorio.DIEZ_MINUTOS -> inicio.minusMinutes(10)
            Recordatorio.UN_DIA -> inicio.minusDays(1)
            Recordatorio.SIN_RECORDATORIO -> null
        }
    }

    /**
     * Programa (o reemplaza) la alarma del evento. Si ya no lleva recordatorio se cancela
     * junto con su notificación; si el aviso ya pasó solo se quita la alarma pendiente.
     */
    fun programar(context: Context, evento: Evento) {
        val momento = momentoAviso(evento)
        if (momento == null) {
            cancelar(context, evento.id)
            return
        }
        if (!momento.isAfter(LocalDateTime.now())) {
            cancelarAlarma(context, evento.id)
            return
        }
        val alarmas = context.getSystemService(AlarmManager::class.java)
        val disparo = momento.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val operacion = PendingIntent.getBroadcast(
            context,
            evento.id.toInt(),
            intentAlarma(context).putExtra(EXTRA_ID_EVENTO, evento.id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // Con USE_EXACT_ALARM el permiso siempre está concedido, pero si no lo estuviera
        // se usa una alarma inexacta en vez de lanzar SecurityException.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmas.canScheduleExactAlarms()) {
            alarmas.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, disparo, operacion)
        } else {
            alarmas.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, disparo, operacion)
        }
    }

    /** Cancela la alarma del evento y quita su notificación si se estaba mostrando. */
    fun cancelar(context: Context, id: Long) {
        cancelarAlarma(context, id)
        NotificationManagerCompat.from(context).cancel(id.toInt())
    }

    /** Crea el canal de recordatorios. Se puede llamar las veces que sea. */
    fun crearCanal(context: Context) {
        val canal = NotificationChannel(
            CANAL,
            context.getString(R.string.canal_recordatorios_nombre),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { description = context.getString(R.string.canal_recordatorios_descripcion) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
    }

    /** Vuelve a programar los eventos de hoy en adelante. Bloqueante: llamar fuera del hilo principal. */
    fun reprogramarTodos(context: Context) {
        EventoRepositorio.obtener(context).eventosDesde(LocalDate.now())
            .forEach { programar(context, it) }
    }

    private fun cancelarAlarma(context: Context, id: Long) {
        val operacion = PendingIntent.getBroadcast(
            context,
            id.toInt(),
            intentAlarma(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        ) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(operacion)
        operacion.cancel()
    }

    private fun intentAlarma(context: Context) =
        Intent(context, ReceptorRecordatorio::class.java).setAction(ACCION_RECORDATORIO)
}

/**
 * Ejecuta [trabajo] en segundo plano (Dispatchers.IO) manteniendo vivo el broadcast
 * con goAsync() hasta que termine.
 */
internal fun BroadcastReceiver.enSegundoPlano(trabajo: () -> Unit) {
    val pendiente = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
        try {
            trabajo()
        } finally {
            pendiente.finish()
        }
    }
}
