package com.nocheconfy.ethia.eco

import android.content.Context
import android.content.SharedPreferences

/** La casa en el móvil: Eco con sus SharedPreferences de siempre («eco»), una sola para toda la app. */
fun Eco.Companion.de(ctx: Context): Eco = EcoAndroid.unico ?: synchronized(EcoAndroid) {
    EcoAndroid.unico ?: Eco(EcoAndroid.Preferencias(ctx.applicationContext.getSharedPreferences(com.nocheconfy.ethia.datos.Almacenes.ECO, Context.MODE_PRIVATE))).also { EcoAndroid.unico = it }
}

internal object EcoAndroid {
    @Volatile var unico: Eco? = null

    class Preferencias(private val sp: SharedPreferences) : Libreta {
        override fun getString(clave: String, porDefecto: String?) = sp.getString(clave, porDefecto)
        override fun getLong(clave: String, porDefecto: Long) = sp.getLong(clave, porDefecto)
        override fun getBoolean(clave: String, porDefecto: Boolean) = sp.getBoolean(clave, porDefecto)
        override fun edit(): Libreta.Edicion = Edicion(sp.edit())

        private class Edicion(private val e: SharedPreferences.Editor) : Libreta.Edicion {
            override fun putString(clave: String, valor: String?): Libreta.Edicion { e.putString(clave, valor); return this }
            override fun putLong(clave: String, valor: Long): Libreta.Edicion { e.putLong(clave, valor); return this }
            override fun putBoolean(clave: String, valor: Boolean): Libreta.Edicion { e.putBoolean(clave, valor); return this }
            override fun remove(clave: String): Libreta.Edicion { e.remove(clave); return this }
            override fun clear(): Libreta.Edicion { e.clear(); return this }
            override fun apply() { e.apply() }
        }
    }
}
