package com.richi_mc.proyectodamn.notificaciones

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.view.View
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.richi_mc.proyectodamn.MainActivity
import com.richi_mc.proyectodamn.R
import com.richi_mc.proyectodamn.data.EventoRepositorio
import com.richi_mc.proyectodamn.model.Estatus
import com.richi_mc.proyectodamn.model.Evento
import com.richi_mc.proyectodamn.model.Recordatorio
import com.richi_mc.proyectodamn.ui.formato
import com.richi_mc.proyectodamn.ui.formatoCorto

/** Recibe la alarma de un evento y publica su notificación de recordatorio. */
class ReceptorRecordatorio : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra(Recordatorios.EXTRA_ID_EVENTO, -1)
        if (id < 0) return
        val contexto = context.applicationContext
        enSegundoPlano {
            // El evento pudo borrarse o marcarse como realizado después de programar la alarma.
            val evento = EventoRepositorio.obtener(contexto).obtener(id)
            if (evento != null && evento.estatus != Estatus.REALIZADO) notificar(contexto, evento)
        }
    }

    private fun notificar(context: Context, evento: Evento) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return
        Recordatorios.crearCanal(context)

        val titulo = titulo(context, evento)
        val abrirApp = PendingIntent.getActivity(
            context,
            evento.id.toInt(),
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notificacion = NotificationCompat.Builder(context, Recordatorios.CANAL)
            .setSmallIcon(R.drawable.ic_notifications)
            // Título y texto también sirven de respaldo donde no se muestre la vista personalizada.
            .setContentTitle(titulo)
            .setContentText(evento.descripcion)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(vista(context, evento, titulo, completa = false))
            .setCustomBigContentView(vista(context, evento, titulo, completa = true))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(abrirApp)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(evento.id.toInt(), notificacion)
    }

    private fun titulo(context: Context, evento: Evento): String = when (evento.recordatorio) {
        Recordatorio.AL_MOMENTO -> context.getString(R.string.notificacion_titulo_al_momento, evento.categoria)
        Recordatorio.DIEZ_MINUTOS -> context.getString(R.string.notificacion_titulo_diez_minutos, evento.categoria)
        Recordatorio.UN_DIA -> context.getString(R.string.notificacion_titulo_un_dia, evento.categoria)
        Recordatorio.SIN_RECORDATORIO -> evento.categoria
    }

    /**
     * Llena `notification_evento.xml`. La vista compacta solo deja título, descripción y
     * fecha/hora; la expandida muestra además contacto, ubicación y estatus.
     */
    private fun vista(context: Context, evento: Evento, titulo: String, completa: Boolean) =
        RemoteViews(context.packageName, R.layout.notification_evento).apply {
            setTextViewText(R.id.titulo, titulo)
            setTextViewText(R.id.descripcion, evento.descripcion)
            setTextViewText(
                R.id.fecha_hora,
                context.getString(
                    R.string.notificacion_fecha_hora, evento.fecha.formatoCorto(), evento.hora.formato()
                ),
            )
            if (completa && evento.contacto.isNotBlank()) {
                setTextViewText(R.id.contacto, context.getString(R.string.notificacion_contacto, evento.contacto))
            } else {
                setViewVisibility(R.id.contacto, View.GONE)
            }
            if (completa && evento.ubicacion.isNotBlank()) {
                setTextViewText(R.id.ubicacion, evento.ubicacion)
            } else {
                setViewVisibility(R.id.ubicacion, View.GONE)
            }
            if (completa) {
                setTextViewText(
                    R.id.estatus,
                    context.getString(
                        R.string.notificacion_estatus, evento.categoria, context.getString(evento.estatus.etiqueta)
                    ),
                )
            } else {
                setViewVisibility(R.id.estatus, View.GONE)
            }
        }
}
