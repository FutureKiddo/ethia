package com.nocheconfy.kosmia.eco

/**
 * Donde guarda la casa lo suyo (la sesión, la cola, el nombre…): en el móvil, unas SharedPreferences
 * (EcoAndroid.kt); en el PC, un archivo (pc/…/Almacen.kt). Los mismos nombres que SharedPreferences, para que
 * Eco.kt no cambie.
 */
interface Libreta {
    fun getString(clave: String, porDefecto: String?): String?
    fun getLong(clave: String, porDefecto: Long): Long
    fun getBoolean(clave: String, porDefecto: Boolean): Boolean
    fun edit(): Edicion

    interface Edicion {
        fun putString(clave: String, valor: String?): Edicion
        fun putLong(clave: String, valor: Long): Edicion
        fun putBoolean(clave: String, valor: Boolean): Edicion
        fun remove(clave: String): Edicion
        fun clear(): Edicion
        fun apply()
    }
}
