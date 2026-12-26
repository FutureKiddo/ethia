package com.nocheconfy.kosmia.ui

import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import com.nocheconfy.kosmia.logica.Libro
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Fotogramas en mitad de cada animación (el reloj se para y avanza a mano), para ver que no hay
 * saltos, cosas que se pisan ni huecos raros entre un estado y otro.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
class AnimacionesTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun fotogramas(nombre: String, n: Int, pasoMs: Long) {
        repeat(n) { i ->
            compose.foto("animaciones/$nombre/${"%02d".format(i)}")
            compose.mainClock.advanceTimeBy(pasoMs)
        }
    }

    private fun quieto() { compose.mainClock.advanceTimeBy(2500) }

    private fun ver(m: SemanticsMatcher) {
        compose.bajarHasta(m)
        compose.mainClock.advanceTimeBy(600)
    }

    @Test fun entradaDeHoy() {
        compose.mainClock.autoAdvance = false
        compose.montar()
        fotogramas("01-entrada-hoy", 16, 60)
    }

    @Test fun deHoyAlMosaico() {
        compose.mainClock.autoAdvance = false
        compose.montar(); quieto()
        compose.onNode(pulsar("Tus hábitos")).performClick()
        fotogramas("02-hoy-a-mosaico", 14, 40)
    }

    @Test fun tarjetaQueCreceHastaSuPagina() {
        compose.mainClock.autoAdvance = false
        compose.montar(inicio = listOf(Ruta.Hoy, Ruta.Habitos)); quieto()
        compose.onNode(pulsar("Abrir Leer 20 minutos")).performClick()
        fotogramas("03-tarjeta-a-detalle", 16, 40)
        quieto()
        compose.onNode(pulsar("Volver")).performClick()
        fotogramas("04-detalle-a-tarjeta", 16, 40)
    }

    @Test fun marcarYElVistoQueSeDibuja() {
        compose.mainClock.autoAdvance = false
        compose.montar(); quieto()
        ver(pulsar("Marcar Leer 20 minutos"))
        compose.onNode(pulsar("Marcar Leer 20 minutos")).performClick()
        fotogramas("05-marcar", 12, 32)
    }

    @Test fun elAroSeVuelveSello() {
        // todo hecho menos «Leer»: al marcarlo se cierra el día
        val l = Demo.todoHecho()
        val libro = Libro(l.habitos, l.registros.filterNot { it.habito == "leer" && it.fecha == Demo.DIA })
        compose.mainClock.autoAdvance = false
        compose.montar(libro); quieto()
        ver(pulsar("Marcar Leer 20 minutos"))
        compose.onNode(pulsar("Marcar Leer 20 minutos")).performClick()
        fotogramas("06-dia-cerrado", 24, 70)
        // y arriba del todo: el aro ya es sello
        compose.bajarHasta(hasText("Hoy"))
        quieto()
        compose.foto("animaciones/06-dia-cerrado/zz-sello-quieto")
    }

    @Test fun deslizarUnaFila() {
        compose.mainClock.autoAdvance = false
        compose.montar(); quieto()
        ver(hasText("Estudiar"))
        val fila = compose.onNodeWithText("Estudiar")
        fila.performTouchInput { down(centerLeft) }
        compose.mainClock.advanceTimeBy(32)
        for ((i, x) in listOf(60f, 140f, 220f, 300f, 380f).withIndex()) {
            fila.performTouchInput { moveTo(centerLeft.copy(x = centerLeft.x + x)) }
            compose.mainClock.advanceTimeBy(32)
            compose.foto("animaciones/07-fila-desliza/${"%02d".format(i)}")
        }
        fila.performTouchInput { up() }
        fotogramas("07-fila-desliza/suelta", 10, 40)
    }

    @Test fun cartasQueVuelan() {
        compose.mainClock.autoAdvance = false
        compose.montar(inicio = listOf(Ruta.Hoy, Ruta.UnaAUna)); quieto()
        val carta = compose.onNodeWithText("Estudiar")
        carta.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(32)
        for ((i, x) in listOf(50f, 120f, 200f, 280f).withIndex()) {
            carta.performTouchInput { moveTo(center.copy(x = center.x + x)) }
            compose.mainClock.advanceTimeBy(32)
            compose.foto("animaciones/08-carta/arrastre-${"%02d".format(i)}")
        }
        carta.performTouchInput { up() }
        fotogramas("08-carta/vuela", 14, 32)
        quieto()
        // a la izquierda («luego»), con el botón
        compose.onNodeWithText("En 30 min").performClick()
        fotogramas("08-carta/luego", 12, 32)
    }

    @Test fun hojaQueSube() {
        compose.mainClock.autoAdvance = false
        compose.montar(inicio = listOf(Ruta.Hoy, Ruta.Habitos)); quieto()
        compose.onNodeWithText("Nuevo hábito").performClick()
        fotogramas("09-hoja-sube", 12, 40)
        quieto()
        compose.onNode(hasSetTextAction() and hasContentDescription("Escribe un hábito")).performTextInput("gimnasio L X V a las 18")
        fotogramas("10-piezas-entendidas", 10, 40)
    }

    @Test fun avisoConDeshacer() {
        compose.mainClock.autoAdvance = false
        compose.montar(); quieto()
        compose.onNode(hasSetTextAction() and hasContentDescription("Escribe un hábito")).performTextInput("meditar 10 min")
        quieto()
        compose.onNode(pulsar("Crear hábito")).performClick()
        fotogramas("11-creado-y-aviso", 12, 40)
    }

    @Test fun semanaQueLlega() {
        compose.mainClock.autoAdvance = false
        compose.montar(inicio = listOf(Ruta.Hoy, Ruta.Semana))
        fotogramas("12-semana-llega", 20, 70)
        compose.onNodeWithText("Mes").performClick()
        fotogramas("13-semana-a-mes", 12, 50)
    }

    @Test fun interruptorConRebote() {
        compose.mainClock.autoAdvance = false
        compose.montar(inicio = listOf(Ruta.Hoy, Ruta.Ajustes)); quieto()
        compose.onNode(pulsar("Sonidos")).performClick()
        fotogramas("14-interruptor", 10, 32)
    }

    @Test fun ahoraQueLate() {
        compose.mainClock.autoAdvance = false
        compose.montar(inicio = listOf(Ruta.Hoy, Ruta.Dia), bucles = true)
        compose.mainClock.advanceTimeBy(2000)
        fotogramas("15-ahora-late", 8, 200)
    }

    @Test fun atrasPredictivo() {
        compose.mainClock.autoAdvance = false
        compose.montar(inicio = listOf(Ruta.Hoy, Ruta.Habitos)); quieto()
        val d = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread { d.dispatchOnBackStarted(BackEventCompat(0f, 400f, 0f, BackEventCompat.EDGE_LEFT)) }
        for ((i, p) in listOf(0.15f, 0.35f, 0.6f, 0.85f).withIndex()) {
            compose.runOnUiThread { d.dispatchOnBackProgressed(BackEventCompat(p * 300f, 400f, p, BackEventCompat.EDGE_LEFT)) }
            compose.mainClock.advanceTimeBy(32)
            compose.foto("animaciones/16-atras/arrastre-${"%02d".format(i)}")
        }
        compose.runOnUiThread { d.onBackPressed() }
        fotogramas("16-atras/suelta", 12, 40)
    }

    @Test fun pulsarEncoge() {
        compose.mainClock.autoAdvance = false
        compose.montar(inicio = listOf(Ruta.Hoy, Ruta.UnaAUna)); quieto()
        val b = compose.onNode(hasText("Hecho") and SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.OnClick))
        b.performTouchInput { down(center) }
        fotogramas("17-pulsar/abajo", 5, 24)
        b.performTouchInput { up() }
        fotogramas("17-pulsar/arriba", 8, 32)
    }
}
