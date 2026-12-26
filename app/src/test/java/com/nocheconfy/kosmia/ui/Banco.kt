package com.nocheconfy.kosmia.ui

import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.ComposeContentTestRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.nocheconfy.kosmia.logica.Libro
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.Sentidos
import com.nocheconfy.kosmia.ui.tema.Sonido
import com.nocheconfy.kosmia.ui.tema.TemaKosmia
import kotlinx.coroutines.flow.MutableStateFlow

/** Unos sentidos que no suenan: apuntan lo que se ha pedido, para comprobarlo. */
class SentidosDePrueba : Sentidos {
    val oidos = ArrayList<Sonido>()
    val sentidas = ArrayList<Haptica>()
    override val sonido = MutableStateFlow(true)
    override val vibracion = MutableStateFlow(true)
    override fun ponerSonido(si: Boolean) { sonido.value = si }
    override fun ponerVibracion(si: Boolean) { vibracion.value = si }
    override fun oir(s: Sonido) { if (sonido.value) oidos += s }
    override fun sentir(h: Haptica, vista: View?) { if (vibracion.value) sentidas += h }
    fun limpiar() { oidos.clear(); sentidas.clear() }
}

/** Todo lo de una prueba: los datos, la navegación y lo que ha sonado. */
class Banco(
    val acc: AccionesDemo,
    val nav: Navegacion,
    val sentidos: SentidosDePrueba,
)

/** Monta Kosmia con datos inventados (día y hora fijos de la demo). */
fun ComposeContentTestRule.montar(
    libro: Libro = Demo.tipico(),
    inicio: List<Ruta> = listOf(Ruta.Hoy),
    letra: Float = 1f,
    menos: Boolean = false,
    bucles: Boolean = false,
    casa: EstadoCasa = EstadoCasa(),
): Banco {
    val b = Banco(AccionesDemo(libro, Demo.DIA, Demo.HORA, casa), Navegacion(inicio), SentidosDePrueba())
    setContent {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, letra)) {
            TemaKosmia(menos, b.sentidos, bucles) { AppKosmia(b.acc, b.nav) }
        }
    }
    return b
}

/** Carpeta de las capturas (build/capturas/…), relativa al módulo. */
fun ComposeContentTestRule.foto(nombre: String) {
    onAllNodes(isRoot()).onFirst().captureRoboImage("build/capturas/$nombre.png")
}

/**
 * Baja por la lista que contiene [m] hasta que se vea. Con el reloj parado el desplazamiento animado no avanza
 * nunca (la prueba se quedaba colgada): el reloj se suelta solo mientras baja y se vuelve a parar.
 */
fun ComposeContentTestRule.bajarHasta(m: SemanticsMatcher) {
    val parado = !mainClock.autoAdvance
    mainClock.autoAdvance = true
    try {
        val suya = onAllNodes(hasScrollAction() and hasAnyDescendant(m))
        if (suya.fetchSemanticsNodes().isNotEmpty()) runCatching { suya.onLast().performScrollToNode(m) }
        // ya está y no va dentro de ninguna lista (un botón fijo): no se desliza nada (si no, pasaba de foto en el carrusel)
        else if (onAllNodes(m).fetchSemanticsNodes().isEmpty()) {
            // aún no está compuesto (lista perezosa): se prueba lista por lista, de la más grande a la más pequeña,
            // hasta que aparece (la fila de herramientas del editor, por ejemplo, no es la lista grande de la página)
            val todas = onAllNodes(hasScrollAction())
            val nodos = todas.fetchSemanticsNodes()
            val orden = nodos.indices.sortedByDescending { nodos[it].size.width.toLong() * nodos[it].size.height }
            for (i in orden) {
                runCatching { todas[i].performScrollToNode(m) }
                if (onAllNodes(m).fetchSemanticsNodes().isNotEmpty()) break
            }
        }
        waitForIdle()
    } finally {
        if (parado) mainClock.autoAdvance = false
    }
}
