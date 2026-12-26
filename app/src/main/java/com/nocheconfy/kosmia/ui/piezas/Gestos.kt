package com.nocheconfy.kosmia.ui.piezas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import com.nocheconfy.kosmia.ui.tema.Curvas
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.LocalMenosMovimiento
import com.nocheconfy.kosmia.ui.tema.LocalSentidos
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.Sonido
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

/**
 * Un botón de «+1» que, si lo mantienes, sigue sumando cada vez más rápido (con su «tic» cada vez).
 */
fun Modifier.repetible(paso: () -> Unit): Modifier = composed {
    val sentidos = LocalSentidos.current
    val vista = LocalView.current
    val actual by rememberUpdatedState(paso)
    val escala = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    this
        .graphicsLayer { scaleX = escala.value; scaleY = escala.value }
        // su propio nodo (no se mezcla con la fila de debajo) y se queda con el toque (la fila no se abre)
        .semantics(mergeDescendants = true) { role = Role.Button; onClick { actual(); true } }
        .pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown().consume()
                scope.launch { escala.animateTo(0.86f, Muelles.efectoRapido()) }
                var repetido = false
                val repetir = scope.launch {
                    delay(380)
                    repetido = true
                    var espera = 120L
                    while (isActive) {
                        sentidos.oir(Sonido.Tic); sentidos.sentir(Haptica.Tic, vista); actual()
                        delay(espera)
                        espera = (espera * 0.88).toLong().coerceAtLeast(55)
                    }
                }
                // null si el dedo se va (scroll, fuera del botón): entonces no suma nada
                val arriba = waitForUpOrCancellation()
                repetir.cancel()
                if (arriba != null) {
                    arriba.consume()
                    if (!repetido) { sentidos.oir(Sonido.Tic); sentidos.sentir(Haptica.Tic, vista); actual() }
                }
                scope.launch { escala.animateTo(1f, spring(0.42f, 650f)) }
            }
        }
}

/**
 * Chispas: cada vez que [disparo] cambia, sale un estallido de 14 puntitos y rayitas desde el centro
 * (se apagan mientras vuelan). Se dibuja fuera del propio elemento, sin cambiar su tamaño.
 */
fun Modifier.chispas(disparo: Int, color: Color, alcance: Float = 1.6f): Modifier = composed {
    val menos = LocalMenosMovimiento.current
    val t = remember { Animatable(1f) }
    LaunchedEffect(disparo) {
        if (disparo == 0 || menos) return@LaunchedEffect
        t.snapTo(0f)
        t.animateTo(1f, tween(650, easing = Curvas.llegar))
    }
    drawWithContent {
        drawContent()
        val p = t.value
        if (p >= 1f) return@drawWithContent
        val r = java.util.Random(disparo * 31L)
        val c = Offset(size.width / 2, size.height / 2)
        val radio = size.minDimension / 2
        repeat(14) { i ->
            val ang = (i / 14.0 * Math.PI * 2) + r.nextDouble() * 0.35
            val lejos = radio * (0.9f + r.nextFloat() * (alcance - 0.9f))
            val d = radio * 0.75f + (lejos - radio * 0.4f) * p
            val o = c + Offset((cos(ang) * d).toFloat(), (sin(ang) * d).toFloat())
            val a = (1f - p) * (0.6f + r.nextFloat() * 0.4f)
            if (i % 2 == 0) {
                drawCircle(color.copy(alpha = a), radius = (2.2f + r.nextFloat() * 2f) * density * (1f - p * 0.5f), center = o)
            } else {
                val largo = 7f * density * (1f - p)
                val fin = o + Offset((cos(ang) * largo).toFloat(), (sin(ang) * largo).toFloat())
                drawLine(color.copy(alpha = a), o, fin, strokeWidth = 2f * density, cap = StrokeCap.Round)
            }
        }
    }
}
