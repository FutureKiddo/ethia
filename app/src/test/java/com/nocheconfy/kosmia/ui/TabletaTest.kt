package com.nocheconfy.kosmia.ui

import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Las pantallas en una tableta (de pie y tumbada), para ver que nada se estira de más. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TabletaTest {
    @get:Rule val compose = createComposeRule()

    private val rutas = listOf(Ruta.Hoy to "hoy", Ruta.UnaAUna to "unaauna", Ruta.Dia to "tudia", Ruta.Habitos to "habitos", Ruta.Detalle("leer") to "detalle", Ruta.Semana to "semana", Ruta.Ajustes to "ajustes")

    private fun todas(orientacion: String) {
        // una sola composición: se navega cambiando la pila
        val b = compose.montar(Demo.tipico())
        rutas.forEach { (r, n) ->
            compose.runOnIdle { b.nav.aHoy(); if (r != Ruta.Hoy) { if (r is Ruta.Detalle) b.nav.ir(Ruta.Habitos); b.nav.ir(r) } }
            compose.waitForIdle()
            compose.foto("tableta/$orientacion/$n")
        }
    }

    @Test @Config(sdk = [35], qualifiers = "w800dp-h1280dp-mdpi") fun dePie() = todas("de-pie")
    @Test @Config(sdk = [35], qualifiers = "w1280dp-h800dp-mdpi") fun tumbada() = todas("tumbada")
}
