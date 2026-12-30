package com.nocheconfy.ethia.mudanza

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.nocheconfy.ethia.BuildConfig
import com.nocheconfy.ethia.datos.Ethia
import com.nocheconfy.ethia.eco.Eco
import com.nocheconfy.ethia.eco.de
import com.nocheconfy.ethia.servicio.Avisos
import com.nocheconfy.ethia.servicio.Sincronizar
import java.io.IOException

/**
 * La mudanza vista desde Ethia (com.nocheconfy.ethia): mira si está Kosmia, se trae TODO con el puente
 * (PuenteMudanza.kt, en la Kosmia 0.3.2), lo comprueba y se lo dice a Elysium Móvil (MUDANZA_HECHA), que es quien
 * luego pregunta si quitar la de antes. En el puente no hace nada.
 */
object Mudanza {
    private const val TAG = "Mudanza"
    private const val PREFS = "ethia_mudanza"
    private const val HECHA = "hecha"
    private const val DESCARTADA = "descartada"
    private const val PERMISOS = "permisosPendientes"

    /** Con este extra = "1" abre Elysium Móvil a Ethia dentro del cambio de apps: se muda sola y vuelve a Elysium. */
    const val EXTRA_ELYSIUM = "elysium.mudanza"

    enum class Vieja { NO, SIN_PUENTE, PUENTE }

    /** Lo que se trajo (para la pantalla) o por qué no se pudo. */
    data class Resultado(
        val ok: Boolean,
        val habitos: Int = 0,
        val dias: Int = 0,
        val motivo: String? = null,
        val avisosAntes: Boolean = false,
        val exactasAntes: Boolean = false,
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** ¿Está Kosmia en el móvil? ¿Y es ya la versión puente (sabe dar sus datos)? */
    fun vieja(ctx: Context): Vieja {
        if (BuildConfig.PUENTE) return Vieja.NO
        val pm = ctx.packageManager
        if (!instalada(ctx, PuenteMudanza.PAQUETE_VIEJO)) return Vieja.NO
        return if (pm.resolveContentProvider(PuenteMudanza.AUTORIDAD, 0) != null) Vieja.PUENTE else Vieja.SIN_PUENTE // la 0.3.1 o antes
    }

    fun instalada(ctx: Context, paquete: String): Boolean = try {
        ctx.packageManager.getPackageInfo(paquete, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    fun hecha(ctx: Context) = prefs(ctx).getBoolean(HECHA, false)

    /** ¿Hay que enseñar la mudanza antes que Ethia? (null: no, Ethia normal). */
    fun queToca(ctx: Context): Vieja? {
        if (BuildConfig.PUENTE) return null
        val p = prefs(ctx)
        if (p.getBoolean(HECHA, false) || p.getBoolean(DESCARTADA, false)) return null
        return vieja(ctx).takeIf { it != Vieja.NO }
    }

    /** «Empezar sin traer nada»: Kosmia se queda como está, con lo suyo. */
    fun descartar(ctx: Context) {
        prefs(ctx).edit().putBoolean(DESCARTADA, true).apply()
    }

    /**
     * La mudanza entera (en un hilo aparte: tarda unos segundos).
     * 1) Pregunta al puente qué hay y qué permisos tenía. 2) Le dice que se retire («mudado»): apaga sus avisos y su
     * casa y se cierra. 3) Pide el paquete y lo comprueba. 4) Lo junta con lo que ya hubiera en Ethia, lo escribe y
     * lo vuelve a leer para ver que quedó igual. 5) Pone los avisos y la casa de Ethia y se lo dice a Elysium.
     * Si algo falla, Ethia vuelve a como estaba y el puente también («volver»): no se pierde nada.
     */
    fun traer(ctx: Context): Resultado {
        val cr = ctx.contentResolver
        val puente = Uri.parse("content://${PuenteMudanza.AUTORIDAD}")
        val contenido = Contenido.deEstaApp(ctx)
        val antes = contenido.leer()
        var retirada = false
        var escrito = false
        return try {
            val info = cr.call(puente, "estado", null, null) ?: return Resultado(false, motivo = "Kosmia no contesta.")
            val avisosAntes = info.getBoolean("avisos")
            val exactasAntes = info.getBoolean("exactas")
            cr.call(puente, "mudado", null, null)
            retirada = true
            Thread.sleep(1500) // a que la de antes se cierre del todo
            val texto = cr.openInputStream(Uri.withAppendedPath(puente, PuenteMudanza.ARCHIVO))?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: throw IOException("no llegó nada")
            val llega = PaqueteMudanza.deTexto(texto)
            val plan = PaqueteMudanza.planear(antes.libro, antes.prefs, llega)
            escrito = true
            contenido.escribir(plan)
            PaqueteMudanza.comparar(plan, contenido.leer())?.let { throw PaqueteMudanza.PaqueteRoto(it) }

            val habitos = llega.libro.habitos.count { !it.borrado }
            val dias = llega.libro.registros.map { it.fecha }.distinct().size
            prefs(ctx).edit()
                .putBoolean(HECHA, true).putBoolean(PERMISOS, true)
                .putLong("cuando", System.currentTimeMillis())
                .putInt("habitos", habitos).putInt("dias", dias)
                .putBoolean("avisosAntes", avisosAntes).putBoolean("exactasAntes", exactasAntes)
                .commit()
            despues(ctx)
            Resultado(true, habitos, dias, avisosAntes = avisosAntes, exactasAntes = exactasAntes)
        } catch (e: Exception) {
            Log.e(TAG, "La mudanza no salió", e)
            if (escrito) runCatching { contenido.escribir(antes) }.onFailure { Log.e(TAG, "Ethia no pudo volver a como estaba", it) }
            if (retirada) runCatching { cr.call(puente, "volver", null, null) }.onFailure { Log.e(TAG, "El puente no pudo volver", it) }
            Resultado(
                false,
                motivo = when (e) {
                    is SecurityException -> "Kosmia no deja pasar tus datos (¿está firmada con otra clave?). No se ha cambiado nada."
                    is PaqueteMudanza.PaqueteRoto -> "Tus datos llegaron incompletos: ${e.message}. No se ha cambiado nada: vuelve a probar."
                    else -> "No se pudieron traer tus datos (${e.message ?: e.javaClass.simpleName}). No se ha cambiado nada."
                },
            )
        }
    }

    /** Ya en Ethia: lo de memoria se lee de cero, y vuelven los avisos, la casa y los widgets de Elysium. */
    private fun despues(ctx: Context) {
        Ethia.olvidar()
        Avisos.canal(ctx)
        Avisos.programar(ctx)
        Sincronizar.cadaRato(ctx)
        if (Eco.de(ctx).conectado) Sincronizar.ahora(ctx)
        Ethia.de(ctx).avisarAElysium()
        avisarAElysium(ctx)
    }

    /**
     * A Elysium Móvil: «ya está, puedes quitar la de antes». Lleva «quien» (el mismo PendingIntent que los datos de
     * los widgets), para que Elysium sepa que lo manda Ethia de verdad.
     */
    fun avisarAElysium(ctx: Context) {
        runCatching {
            val quien = PendingIntent.getBroadcast(
                ctx, 0, Intent("com.nocheconfy.elysium.QUIEN").setPackage(ctx.packageName), PendingIntent.FLAG_IMMUTABLE,
            )
            ctx.sendBroadcast(
                Intent("com.nocheconfy.elysium.MUDANZA_HECHA")
                    .setPackage("com.nocheconfy.elysium")
                    .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
                    .putExtra("de", PuenteMudanza.PAQUETE_VIEJO)
                    .putExtra("a", PuenteMudanza.PAQUETE_NUEVO)
                    .putExtra("quien", quien),
            )
        }
    }

    // ------------------------------------------------------------ permisos, otra vez

    /** Android no pasa los permisos de una app a otra: los avisos y las alarmas exactas se piden de nuevo. */
    data class Permisos(val avisos: Boolean, val exactas: Boolean)

    fun permisos(ctx: Context) = Permisos(
        avisos = Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED,
        exactas = Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java).canScheduleExactAlarms(),
    )

    /** Lo que Kosmia tenía (para pedir solo eso). */
    fun permisosDeAntes(ctx: Context) = Permisos(prefs(ctx).getBoolean("avisosAntes", true), prefs(ctx).getBoolean("exactasAntes", false))

    /** Tras una mudanza, ¿queda algún permiso por volver a dar? (la pantalla «Ya está» sale hasta que no quede). */
    fun faltanPermisos(ctx: Context): Boolean {
        if (!prefs(ctx).getBoolean(PERMISOS, false)) return false
        val ahora = permisos(ctx)
        val antes = permisosDeAntes(ctx)
        return (antes.avisos && !ahora.avisos) || (antes.exactas && !ahora.exactas)
    }

    fun permisosVistos(ctx: Context) {
        prefs(ctx).edit().putBoolean(PERMISOS, false).apply()
    }

    fun resumen(ctx: Context): Resultado = prefs(ctx).let {
        Resultado(true, it.getInt("habitos", 0), it.getInt("dias", 0), avisosAntes = it.getBoolean("avisosAntes", true), exactasAntes = it.getBoolean("exactasAntes", false))
    }

    /** Los ajustes de Android para las alarmas exactas de Ethia. */
    fun abrirAjustesDeAlarmas(ctx: Context): Boolean = abrir(
        ctx,
        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    // ------------------------------------------------------------ quitar y abrir

    /** La pregunta de Android para quitar [paquete] (la de antes desde Ethia, o el propio puente). */
    fun quitar(ctx: Context, paquete: String): Boolean =
        abrir(ctx, Intent(Intent.ACTION_DELETE, Uri.parse("package:$paquete")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun abrirEthia(ctx: Context): Boolean {
        val i = ctx.packageManager.getLaunchIntentForPackage(PuenteMudanza.PAQUETE_NUEVO) ?: return false
        return abrir(ctx, i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun abrir(ctx: Context, i: Intent): Boolean = try {
        ctx.startActivity(i)
        true
    } catch (e: ActivityNotFoundException) {
        false
    }
}
