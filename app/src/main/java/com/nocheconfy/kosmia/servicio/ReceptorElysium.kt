package com.nocheconfy.kosmia.servicio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nocheconfy.kosmia.datos.Kosmia
import com.nocheconfy.kosmia.elysium.Elysium

/**
 * Lo que pide Elysium Móvil para sus widgets de hábitos (solo si lo manda Elysium de verdad):
 * - PEDIR: vuelve a mandarle los hábitos de hoy (al poner un widget, al encender, a las 00:05);
 * - ORDEN `habito_hecho` / `habito_deshacer` con `id`: se hace y se le mandan los datos nuevos.
 */
class ReceptorElysium : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (!Elysium.esDeElysium(intent)) return
        val k = Kosmia.de(ctx)
        // por si la app cambió algo desde otro sitio (la sincronización, el aviso)
        k.recargar()
        when (intent.action) {
            Elysium.PEDIR -> k.avisarAElysium()
            // si la orden cambia algo, Kosmia ya manda los datos nuevos; si no, se mandan igual (el widget espera respuesta)
            Elysium.ORDEN -> if (!k.ordenDeElysium(intent.getStringExtra("orden"), intent.getStringExtra("id"))) k.avisarAElysium()
        }
    }
}
