package com.nocheconfy.ethia.datos

import com.nocheconfy.ethia.BuildConfig

/**
 * Dónde guarda cada versión. El puente (com.nocheconfy.kosmia) sigue con los archivos de Kosmia; Ethia
 * (com.nocheconfy.ethia) tiene los suyos y los llena con la mudanza (mudanza/Mudanza.kt).
 */
object Almacenes {
    /** La base de los hábitos y los registros. */
    val BASE: String = if (BuildConfig.PUENTE) "kosmia.db" else "ethia.db"

    /** Las preferencias de la app: este aparato y el último evento de la casa leído. */
    val PREFS: String = if (BuildConfig.PUENTE) "kosmia" else "ethia"

    /** La casa (Eco) y los sonidos y vibraciones: se llaman igual en las dos. */
    const val ECO = "eco"
    const val SENTIDOS = "sentidos"
}
