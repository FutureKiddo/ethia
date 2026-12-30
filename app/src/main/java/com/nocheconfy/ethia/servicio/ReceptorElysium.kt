package com.nocheconfy.ethia.servicio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.nocheconfy.ethia.datos.Ethia
import com.nocheconfy.ethia.elysium.Elysium
import com.nocheconfy.ethia.mudanza.Mudanza

/**
 * Lo que pide Elysium Móvil para sus widgets de hábitos (solo si lo manda Elysium de verdad):
 * - PEDIR: vuelve a mandarle los hábitos de hoy (al poner un widget, al encender, a las 00:05);
 * - ORDEN `habito_hecho` / `habito_deshacer` con `id`: se hace y se le mandan los datos nuevos.
 */
class ReceptorElysium : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (!Elysium.esDeElysium(intent)) return
        // Ethia recién instalada, con Kosmia aún sin mudar: una lista vacía taparía en el widget los hábitos de Kosmia
        if (Mudanza.queToca(ctx) != null) return
        val k = Ethia.de(ctx)
        // por si la app cambió algo desde otro sitio (la sincronización, el aviso)
        k.recargar()
        when (intent.action) {
            Elysium.PEDIR -> k.avisarAElysium()
            // si la orden cambia algo, Ethia ya manda los datos nuevos; si no, se mandan igual (el widget espera respuesta)
            Elysium.ORDEN -> if (!k.ordenDeElysium(intent.getStringExtra("orden"), intent.getStringExtra("id"))) k.avisarAElysium()
        }
    }
}
