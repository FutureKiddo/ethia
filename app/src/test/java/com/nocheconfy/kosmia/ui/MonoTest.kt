package com.nocheconfy.kosmia.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import com.nocheconfy.kosmia.logica.Progreso
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Random

/**
 * El mono: con cada semilla toca, desliza, escribe y vuelve atrás al azar 70 veces por toda la app,
 * con distintos datos. Después de cada paso comprueba que nada se ha roto (los datos cuadran y la
 * pantalla sigue ahí). Así se prueban combinaciones que a mano no se nos ocurrirían.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class MonoTest(private val semilla: Int) {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "semilla{0}")
        fun semillas(): List<Array<Any>> = (1..10).map { arrayOf<Any>(it) }
    }

    private val textos = listOf("leer 20 min a las 22h", "beber 8 vasos de agua", "gimnasio L X V a las 18", "sin móvil en la cama", "meditar", "estirar 10 min por la mañana", "a", "")

    @Test fun alAzar() {
        val r = Random(semilla.toLong())
        val libro = when (semilla % 5) { 0 -> Demo.vacio(); 1 -> Demo.tipico(); 2 -> Demo.lleno(); 3 -> Demo.todoHecho(); else -> Demo.uno() }
        val b = compose.montar(libro)
        compose.waitForIdle()
        val pasos = ArrayList<String>()
        repeat(70) { paso ->
            val raiz = compose.onAllNodes(isRoot()).onFirst().fetchSemanticsNode().boundsInRoot
            val dado = r.nextInt(100)
            try {
                when {
                    dado < 62 -> {
                        val nodos = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { visible(it.boundsInRoot, raiz) }
                        if (nodos.isNotEmpty()) {
                            val i = r.nextInt(nodos.size)
                            val n = nodos[i]
                            pasos += "toca «${n.config.getOrNull(SemanticsActions.OnClick)?.label ?: n.config.toString().take(60)}»"
                            compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
                            compose.onAllNodes(hasClickAction())[compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().indexOfFirst { it.id == n.id }].performClick()
                        }
                    }
                    dado < 74 -> {
                        val listas = compose.onAllNodes(hasScrollAction())
                        if (listas.fetchSemanticsNodes().isNotEmpty()) {
                            pasos += "desliza"
                            listas[0].performTouchInput { if (r.nextBoolean()) swipeUp() else swipeDown() }
                        }
                    }
                    dado < 84 -> {
                        val nodos = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().filter { visible(it.boundsInRoot, raiz) }
                        if (nodos.isNotEmpty()) {
                            val n = nodos[r.nextInt(nodos.size)]
                            pasos += "arrastra de lado"
                            compose.onAllNodes(hasClickAction())[compose.onAllNodes(hasClickAction()).fetchSemanticsNodes().indexOfFirst { it.id == n.id }]
                                .performTouchInput { if (r.nextBoolean()) swipeRight(left, left + 600f) else swipeLeft(right, right - 600f) }
                        }
                    }
                    dado < 92 -> {
                        val campos = compose.onAllNodes(hasSetTextAction())
                        if (campos.fetchSemanticsNodes().isNotEmpty()) {
                            val t = textos[r.nextInt(textos.size)]
                            pasos += "escribe «$t»"
                            campos[0].performTextInput(t)
                        }
                    }
                    else -> {
                        pasos += "atrás"
                        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
                    }
                }
                compose.waitForIdle()
            } catch (e: AssertionError) {
                // un nodo que se fue mientras tanto (una animación de salida): se ignora y se sigue
                pasos += "(se fue: ${e.message?.take(60)})"
            }
            // lo que nunca puede pasar
            val l = b.acc.libro.value
            val d = Progreso.dia(l, Demo.DIA)
            assertTrue("paso $paso: hechos > total\n${pasos.joinToString("\n")}", d.hechos <= d.total)
            assertTrue("paso $paso: la pila de pantallas está vacía", b.nav.pila.isNotEmpty())
            assertTrue("paso $paso: valores negativos", l.registros.none { it.valor < 0 })
            compose.onAllNodes(isRoot()).onFirst().assertExistsCompat()
        }
        compose.foto("mono/semilla-$semilla-final")
        println("Mono $semilla: ${pasos.size} pasos\n" + pasos.joinToString("\n"))
    }

    private fun visible(b: Rect, raiz: Rect) = b.width > 0 && b.height > 0 && b.center.x in raiz.left..raiz.right && b.center.y in raiz.top..raiz.bottom
}

private fun androidx.compose.ui.test.SemanticsNodeInteraction.assertExistsCompat() { assertExists() }
