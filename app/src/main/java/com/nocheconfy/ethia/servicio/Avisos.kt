package com.nocheconfy.ethia.servicio

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.nocheconfy.ethia.R
import com.nocheconfy.ethia.datos.Ethia
import com.nocheconfy.ethia.logica.Habito
import com.nocheconfy.ethia.logica.Recordatorios
import com.nocheconfy.ethia.ui.MainActivity
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Los avisos de los hábitos. Solo hay UNA alarma puesta a la vez: la del siguiente aviso
 * (al sonar, se pone la siguiente). Cada aviso trae «Hecho» y «En 30 min».
 */
class Avisos : BroadcastReceiver() {

    override fun onReceive(ctx: Context, intent: Intent) {
        val k = Ethia.de(ctx)
        k.recargar()
        when (intent.action) {
            AVISO -> {
                val ahora = LocalDateTime.now()
                val minuto = intent.getLongExtra(EXTRA_CUANDO, 0)
                val libro = k.libro.value
                // todos los que tocaban a ese minuto (y siguen sin hacer)
                val cuando = if (minuto > 0) LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(minuto), ZoneId.systemDefault()) else ahora
                val hoy = cuando.toLocalDate()
                Recordatorios.pendientesA(libro, cuando).forEach { avisar(ctx, it, Recordatorios.texto(it, libro, hoy)) }
                programar(ctx)
            }
            REPETIR -> {
                val id = intent.getStringExtra(EXTRA_HABITO) ?: return
                val libro = k.libro.value
                val h = libro.habito(id) ?: return
                if (!h.cumple(libro.valor(h.id, LocalDate.now()))) avisar(ctx, h, Recordatorios.texto(h, libro, LocalDate.now()))
            }
            HECHO -> {
                val id = intent.getStringExtra(EXTRA_HABITO) ?: return
                k.completar(id)
                ctx.getSystemService(NotificationManager::class.java).cancel(id.hashCode())
            }
            LUEGO -> {
                val id = intent.getStringExtra(EXTRA_HABITO) ?: return
                ctx.getSystemService(NotificationManager::class.java).cancel(id.hashCode())
                val am = ctx.getSystemService(AlarmManager::class.java)
                val en = System.currentTimeMillis() + 30 * 60_000L
                val pi = PendingIntent.getBroadcast(
                    ctx, ("r" + id).hashCode(),
                    Intent(ctx, Avisos::class.java).setAction(REPETIR).putExtra(EXTRA_HABITO, id),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                poner(am, en, pi)
            }
        }
    }

    companion object {
        const val AVISO = "com.nocheconfy.ethia.AVISO"
        const val REPETIR = "com.nocheconfy.ethia.REPETIR"
        const val HECHO = "com.nocheconfy.ethia.HECHO"
        const val LUEGO = "com.nocheconfy.ethia.LUEGO"
        const val EXTRA_HABITO = "habito"
        const val EXTRA_CUANDO = "cuando"
        const val CANAL = "avisos"

        /** Pone la alarma del siguiente aviso (o la quita si no hay ninguno). */
        fun programar(ctx: Context) {
            val am = ctx.getSystemService(AlarmManager::class.java)
            val siguiente = Recordatorios.siguiente(Ethia.de(ctx).libro.value, LocalDateTime.now())
            val intent = Intent(ctx, Avisos::class.java).setAction(AVISO)
            if (siguiente == null) {
                PendingIntent.getBroadcast(ctx, 1, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let { am.cancel(it) }
                return
            }
            val ms = siguiente.first.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val pi = PendingIntent.getBroadcast(ctx, 1, intent.putExtra(EXTRA_CUANDO, ms), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            poner(am, ms, pi)
        }

        /** El puente ya mudado: quita la alarma del siguiente aviso y los avisos que se vean (Ethia los pone de nuevo). */
        fun quitarTodo(ctx: Context) {
            val intent = Intent(ctx, Avisos::class.java).setAction(AVISO)
            PendingIntent.getBroadcast(ctx, 1, intent, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
                ?.let { ctx.getSystemService(AlarmManager::class.java).cancel(it) }
            ctx.getSystemService(NotificationManager::class.java).cancelAll()
        }

        private fun poner(am: AlarmManager, ms: Long, pi: PendingIntent) {
            val exacta = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
            if (exacta) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi)
        }

        fun canal(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CANAL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CANAL, ctx.getString(R.string.canal_avisos), NotificationManager.IMPORTANCE_DEFAULT).apply {
                        description = ctx.getString(R.string.canal_avisos_desc)
                    }
                )
            }
        }

        private fun avisar(ctx: Context, h: Habito, texto: String) {
            if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
            canal(ctx)
            fun accion(accion: String, cod: String) = PendingIntent.getBroadcast(
                ctx, (cod + h.id).hashCode(),
                Intent(ctx, Avisos::class.java).setAction(accion).putExtra(EXTRA_HABITO, h.id),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val abrir = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val n = android.app.Notification.Builder(ctx, CANAL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle(h.nombre)
                .setContentText(texto)
                .setColor(0xFF000000.toInt())
                // Desde Android 7 el Builder del sistema oculta la hora si no se pide.
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .setContentIntent(abrir)
                .setAutoCancel(true)
                .setCategory(android.app.Notification.CATEGORY_REMINDER)
                .addAction(android.app.Notification.Action.Builder(null, ctx.getString(R.string.hecho), accion(HECHO, "h")).build())
                .addAction(android.app.Notification.Action.Builder(null, ctx.getString(R.string.luego), accion(LUEGO, "l")).build())
                .build()
            ctx.getSystemService(NotificationManager::class.java).notify(h.id.hashCode(), n)
        }
    }
}

/** Al encender el móvil, cambiar la hora o actualizar la app: vuelve a poner el aviso y la sincronización. */
class Arranque : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Avisos.programar(ctx)
        Sincronizar.cadaRato(ctx)
    }
}
