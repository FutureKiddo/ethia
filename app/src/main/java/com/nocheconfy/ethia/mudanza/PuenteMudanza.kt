package com.nocheconfy.ethia.mudanza

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.ComponentName
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.Process
import android.util.Log
import androidx.work.WorkManager
import com.nocheconfy.ethia.servicio.Avisos
import com.nocheconfy.ethia.servicio.Sincronizar
import java.io.FileNotFoundException

/**
 * El puente de la mudanza: solo va encendido en la versión puente (com.nocheconfy.kosmia 0.3.2, compilada con
 * -Ppuente=true; en Ethia está apagado en el manifiesto).
 *
 * Solo lo puede abrir una app firmada con la misma clave (permiso com.nocheconfy.ethia.permission.MIGRAR, de
 * nivel «signature») y, además, solo Ethia (com.nocheconfy.ethia).
 *
 *  - call("estado") → cuántos hábitos y registros hay, si ya se mudó y qué permisos tenía (avisos, exactas).
 *  - call("mudado") → la de antes se retira: apaga lo que la despierta (avisos, Elysium, el arranque, «Compartir»),
 *                     quita su sincronización con la casa (Ethia se lleva la sesión: no pueden usarla las dos) y
 *                     sus notificaciones y, si estaba abierta, se cierra. Al volver a abrirla solo enseña «Ya usas
 *                     Ethia».
 *  - openFile("todo.json") → el paquete (PaqueteMudanza), por una tubería.
 *  - call("volver") → si la mudanza falla a medias, todo vuelve a como estaba.
 */
class PuenteMudanza : ContentProvider() {
    companion object {
        const val PAQUETE_VIEJO = "com.nocheconfy.kosmia"
        const val PAQUETE_NUEVO = "com.nocheconfy.ethia"
        const val AUTORIDAD = "$PAQUETE_VIEJO.puente"
        const val ARCHIVO = "todo.json"
        private const val PREFS = "ethia_puente"
        private const val MUDADO = "mudado"
        private const val TAG = "PuenteMudanza"

        /** ¿Este puente ya se mudó a Ethia? Lo mira la app al arrancar. */
        fun mudado(ctx: Context): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(MUDADO, false)

        /** Lo que despierta a la app sin abrirla (el código es com.nocheconfy.ethia también en el puente). */
        private val QUE_SE_APAGA = listOf("servicio.Avisos", "servicio.ReceptorElysium", "servicio.Arranque", "ui.Compartir")
            .map { "com.nocheconfy.ethia.$it" }

        /** La de antes se retira ([si]) o vuelve a estar como siempre. */
        fun retirarse(ctx: Context, si: Boolean) {
            val pm = ctx.packageManager
            val estado = if (si) PackageManager.COMPONENT_ENABLED_STATE_DISABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
            for (clase in QUE_SE_APAGA) {
                try {
                    pm.setComponentEnabledSetting(ComponentName(ctx.packageName, clase), estado, PackageManager.DONT_KILL_APP)
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo cambiar $clase", e)
                }
            }
            if (si) {
                WorkManager.getInstance(ctx).cancelAllWork()
                Avisos.quitarTodo(ctx)
            } else {
                Avisos.programar(ctx)
                Sincronizar.cadaRato(ctx)
            }
        }
    }

    override fun onCreate(): Boolean = true

    /** Solo Ethia (el permiso ya exige la misma firma; esto es por si acaso). */
    private fun comprobarQuienPide() {
        val quien = callingPackage
        if (quien != PAQUETE_NUEVO) throw SecurityException("La mudanza solo es para Ethia ($quien no)")
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        comprobarQuienPide()
        val ctx = context!!
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return when (method) {
            "estado" -> {
                val libro = Contenido.deEstaApp(ctx).leer().libro
                Bundle().apply {
                    putInt("version", PaqueteMudanza.VERSION)
                    putBoolean(MUDADO, prefs.getBoolean(MUDADO, false))
                    putInt("habitos", libro.habitos.size)
                    putInt("registros", libro.registros.size)
                    putBoolean("avisos", avisosPermitidos(ctx))
                    putBoolean("exactas", Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms())
                }
            }
            "mudado" -> {
                prefs.edit().putBoolean(MUDADO, true).putLong("cuando", System.currentTimeMillis()).commit()
                retirarse(ctx, true)
                // Si la app estaba abierta, se cierra del todo: Ethia espera un poco antes de pedir el paquete,
                // que vuelve a abrir solo este puente.
                Handler(Looper.getMainLooper()).postDelayed({ Process.killProcess(Process.myPid()) }, 400)
                Bundle().apply { putBoolean("ok", true) }
            }
            "volver" -> {
                prefs.edit().putBoolean(MUDADO, false).commit()
                retirarse(ctx, false)
                Bundle().apply { putBoolean("ok", true) }
            }
            else -> throw IllegalArgumentException("No sé hacer «$method»")
        }
    }

    private fun avisosPermitidos(ctx: Context): Boolean {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val permiso = Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permiso && nm.areNotificationsEnabled()
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        comprobarQuienPide()
        if (uri.lastPathSegment != ARCHIVO || mode != "r") throw FileNotFoundException(uri.toString())
        val ctx = context!!
        val (leer, escribir) = ParcelFileDescriptor.createReliablePipe()
        Thread({
            try {
                val texto = PaqueteMudanza.aTexto(Contenido.deEstaApp(ctx).leer())
                ParcelFileDescriptor.AutoCloseOutputStream(escribir).use { it.write(texto.toByteArray(Charsets.UTF_8)) }
            } catch (e: Exception) {
                Log.e(TAG, "El paquete se cortó", e)
                try {
                    escribir.closeWithError(e.message ?: "error")
                } catch (_: Exception) {
                }
            }
        }, "mudanza-paquete").start()
        return leer
    }

    override fun getType(uri: Uri): String = "application/json"
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, s: String?, a: Array<out String>?): Int = 0
}
