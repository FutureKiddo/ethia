package com.nocheconfy.kosmia.ui

import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.nocheconfy.kosmia.logica.Libro
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Cada pantalla con cada juego de datos (normal, vacío, uno, lleno de nombres largos, todo hecho)
 * y con la letra normal y grande. Una captura arriba y otra abajo de cada pantalla, más las hojas.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class CapturasTest(private val datos: String, private val letra: Float) {

    @get:Rule val compose = createComposeRule()

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}-letra{1}")
        fun casos(): List<Array<Any>> = listOf("tipico", "vacio", "uno", "lleno", "todohecho").flatMap { d -> listOf(1f, 1.3f).map { arrayOf<Any>(d, it) } }
    }

    private fun libro(): Libro = when (datos) {
        "vacio" -> Demo.vacio()
        "uno" -> Demo.uno()
        "lleno" -> Demo.lleno()
        "todohecho" -> Demo.todoHecho()
        else -> Demo.tipico()
    }

    private val unId get() = when (datos) { "uno" -> "uno"; "lleno" -> "x0"; "todohecho" -> "agua"; else -> "leer" }
    private val nombre get() = "$datos-${if (letra > 1f) "grande" else "normal"}"

    private fun bajar() {
        repeat(2) {
            compose.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp(durationMillis = 250) }
            compose.waitForIdle()
        }
    }

    private fun pantalla(r: Ruta, clave: String, conScroll: Boolean = true) {
        compose.montar(libro(), if (r == Ruta.Hoy) listOf(Ruta.Hoy) else listOf(Ruta.Hoy, r), letra)
        compose.waitForIdle()
        compose.foto("pantallas/$clave/$nombre-1arriba")
        if (conScroll) {
            bajar()
            compose.foto("pantallas/$clave/$nombre-2abajo")
        }
    }

    @Test fun hoy() = pantalla(Ruta.Hoy, "hoy")
    @Test fun unaAUna() = pantalla(Ruta.UnaAUna, "unaauna", conScroll = false)
    @Test fun tuDia() = pantalla(Ruta.Dia, "tudia")
    @Test fun habitos() = pantalla(Ruta.Habitos, "habitos")
    @Test fun semana() = pantalla(Ruta.Semana, "semana")
    @Test fun ajustes() = pantalla(Ruta.Ajustes, "ajustes")

    @Test fun detalle() {
        if (datos == "vacio") return
        pantalla(Ruta.Detalle(unId), "detalle")
    }

    @Test fun hojaNuevo() {
        val b = compose.montar(libro(), listOf(Ruta.Hoy), letra)
        compose.runOnIdle { b.nav.hoja = HojaAbierta.Nuevo("leer 20 min a las 22h") }
        compose.waitForIdle()
        compose.foto("hojas/nuevo/$nombre")
    }

    @Test fun hojaEditar() {
        if (datos == "vacio") return
        val b = compose.montar(libro(), listOf(Ruta.Hoy, Ruta.Detalle(unId)), letra)
        compose.runOnIdle { b.nav.hoja = HojaAbierta.Editar(unId) }
        compose.waitForIdle()
        compose.foto("hojas/editar/$nombre")
    }
}
