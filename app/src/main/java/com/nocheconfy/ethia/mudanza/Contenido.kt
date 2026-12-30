package com.nocheconfy.ethia.mudanza

import android.content.Context
import com.nocheconfy.ethia.datos.Almacenes
import com.nocheconfy.ethia.datos.Base
import java.io.IOException

/**
 * Todo lo de la app en este móvil, como paquete de mudanza: el puente lo da ([leer]) y Ethia lo coloca
 * ([escribir]). [nombres]: el archivo de preferencias de cada papel (APP, ECO, SENTIDOS).
 */
class Contenido(private val ctx: Context, private val base: Base, private val nombres: Map<String, String>) {

    fun leer(): PaqueteMudanza.Paquete = PaqueteMudanza.Paquete(
        base.libro(),
        nombres.mapValues { (_, nombre) ->
            @Suppress("UNCHECKED_CAST")
            (ctx.getSharedPreferences(nombre, Context.MODE_PRIVATE).all.filterValues { it != null } as Map<String, Any>)
        },
    )

    /** Deja la base y las preferencias exactamente como en [p] (lo que no viene en [p] se quita). */
    fun escribir(p: PaqueteMudanza.Paquete) {
        base.reemplazar(p.libro)
        for ((papel, nombre) in nombres) {
            val e = ctx.getSharedPreferences(nombre, Context.MODE_PRIVATE).edit().clear()
            for ((clave, v) in p.prefs[papel].orEmpty()) {
                when (v) {
                    is Boolean -> e.putBoolean(clave, v)
                    is Int -> e.putInt(clave, v)
                    is Long -> e.putLong(clave, v)
                    is Float -> e.putFloat(clave, v)
                    is String -> e.putString(clave, v)
                    is Set<*> -> e.putStringSet(clave, v.map { it.toString() }.toSet())
                }
            }
            if (!e.commit()) throw IOException("no se pudieron guardar los ajustes")
        }
    }

    companion object {
        /** Lo de esta app (en el puente, los archivos de Kosmia; en Ethia, los suyos). */
        fun deEstaApp(ctx: Context) = Contenido(
            ctx, Base.de(ctx),
            mapOf(PaqueteMudanza.APP to Almacenes.PREFS, PaqueteMudanza.ECO to Almacenes.ECO, PaqueteMudanza.SENTIDOS to Almacenes.SENTIDOS),
        )
    }
}
