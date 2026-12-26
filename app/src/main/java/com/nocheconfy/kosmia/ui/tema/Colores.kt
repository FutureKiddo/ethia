package com.nocheconfy.kosmia.ui.tema

import androidx.compose.ui.graphics.Color

// Aparte de Tema.kt (que lleva las fuentes del móvil): los colores los usa también Kosmia para el PC (pc/).
/**
 * La base es Elysium (Dylancius): negro, paneles sin bordes ni sombras, Inter Tight en los títulos.
 * Lo que en Elysium es blanco «mármol» (la tarjeta protagonista, el botón principal, el progreso) en Kosmia es Egeo.
 */
object Colores {
    val Fondo = Color(0xFF000000)
    val Hondo = Color(0xFF0B0B0C)
    val Panel = Color(0xFF141416)
    val Panel2 = Color(0xFF1C1C1F)
    val Panel3 = Color(0xFF26262A)
    val Apagado = Color(0xFF3A3A3F)
    val Tinta = Color(0xFFF5F5F7)
    val Tinta2 = Color(0xFFD1D1D6)
    val Gris = Color(0xFFA1A1A6)
    val Gris2 = Color(0xFF8E8E93)

    /** El color de Kosmia: el mar Egeo. */
    val Egeo = Color(0xFF6ED2DC)
    val EgeoMedio = Color(0xFF3F8F97)
    val EgeoHondo = Color(0xFF1F3E42)
    val EgeoNoche = Color(0xFF0E2124)

    /** La tinta sobre Egeo (casi negro, con un punto del mar). */
    val SobreEgeo = Color(0xFF031315)
    val Aviso = Color(0xFFFF8A7A)
}
