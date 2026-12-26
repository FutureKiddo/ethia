package com.nocheconfy.kosmia.elysium

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import org.json.JSONObject

/**
 * Elysium Móvil dibuja los widgets de la familia; Kosmia solo le pasa sus hábitos
 * (contrato v1: elysium-movil/docs/widgets-contrato.md, copiado tal cual).
 */
object Elysium {
    private const val PAQUETE = "com.nocheconfy.elysium"
    const val PEDIR = "com.nocheconfy.elysium.PEDIR"
    const val ORDEN = "com.nocheconfy.elysium.ORDEN"

    /** Le manda a Elysium lo último para sus widgets. Si Elysium no está, no pasa nada. */
    fun enviar(ctx: Context, datos: JSONObject, imagen: ByteArray? = null) {
        // Elysium mira quién manda por el creador de este PendingIntent (no se puede falsear).
        val quien = PendingIntent.getBroadcast(
            ctx, 0, Intent("com.nocheconfy.elysium.QUIEN").setPackage(ctx.packageName),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val i = Intent("com.nocheconfy.elysium.DATOS")
            .setPackage(PAQUETE)
            .addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES)
            .putExtra("version", 1)
            .putExtra("quien", quien)
            .putExtra("datos", datos.toString())   // como mucho 100 KB
        if (imagen != null) i.putExtra("imagen", imagen) // solo Apolus: JPEG, 320 px, como mucho 150 KB
        ctx.sendBroadcast(i)
    }

    /** Si este intent lo manda de verdad Elysium (por el creador de su PendingIntent «quien»). */
    fun esDeElysium(intent: Intent): Boolean {
        val quien: PendingIntent? = if (android.os.Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableExtra("quien", PendingIntent::class.java)
        } else {
            @Suppress("DEPRECATION") intent.getParcelableExtra("quien") as? PendingIntent
        }
        return quien?.creatorPackage == PAQUETE
    }
}
