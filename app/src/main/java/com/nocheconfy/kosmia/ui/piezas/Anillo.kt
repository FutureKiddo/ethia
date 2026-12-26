package com.nocheconfy.kosmia.ui.piezas

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Cubic
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.star
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Contador
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos
import com.nocheconfy.kosmia.ui.tema.LocalMenosMovimiento
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.cifras
import com.nocheconfy.kosmia.ui.tema.texto
import kotlin.math.cos
import kotlin.math.sin

/** Las formas de Material 3 Expressive: un círculo que se convierte en «galleta» de 9 lados. */
object Formas {
    val circulo: RoundedPolygon = RoundedPolygon.circle(numVertices = 9)
    val galleta: RoundedPolygon = RoundedPolygon.star(numVerticesPerRadius = 9, innerRadius = 0.82f, rounding = CornerRounding(0.32f), innerRounding = CornerRounding(0.32f))
    val sello = Morph(circulo, galleta)
}

/** Pasa las curvas de una forma (centrada en 0,0 y radio 1) a una ruta de Compose, girada y escalada. */
fun List<Cubic>.enRuta(centro: Offset, radio: Float, giroGrados: Float = 0f, ruta: Path = Path()): Path {
    ruta.reset()
    val a = Math.toRadians(giroGrados.toDouble())
    val c = cos(a).toFloat()
    val s = sin(a).toFloat()
    fun x(px: Float, py: Float) = centro.x + (px * c - py * s) * radio
    fun y(px: Float, py: Float) = centro.y + (px * s + py * c) * radio
    forEachIndexed { i, k ->
        if (i == 0) ruta.moveTo(x(k.anchor0X, k.anchor0Y), y(k.anchor0X, k.anchor0Y))
        ruta.cubicTo(
            x(k.control0X, k.control0Y), y(k.control0X, k.control0Y),
            x(k.control1X, k.control1Y), y(k.control1X, k.control1Y),
            x(k.anchor1X, k.anchor1Y), y(k.anchor1X, k.anchor1Y),
        )
    }
    ruta.close()
    return ruta
}

/**
 * El aro del día. El arco llega con un muelle lento; al cerrarse el día (100 %) el aro se encoge, se
 * llena y se transforma en el sello de 9 lados con un rebote, girando un poco, y dentro aparece el visto.
 */
@Composable
fun AnilloDia(progreso: Float, total: Int, modifier: Modifier = Modifier, tam: Dp = 132.dp, grosor: Dp = 11.dp, etiqueta: String = "del día") {
    val menos = LocalMenosMovimiento.current
    val completo = total > 0 && progreso >= 0.999f
    val arco = remember { Animatable(if (menos) progreso else 0f) }
    val sello = remember { Animatable(if (completo) 1f else 0f) }
    LaunchedEffect(progreso) {
        if (menos) arco.snapTo(progreso) else arco.animateTo(progreso, Muelles.espacialLento())
    }
    LaunchedEffect(completo) {
        val meta = if (completo) 1f else 0f
        if (menos) sello.snapTo(meta)
        else if (completo) { kotlinx.coroutines.delay(220); sello.animateTo(1f, Muelles.rebote()) }
        else sello.animateTo(0f, Muelles.efecto())
    }
    val ruta = remember { Path() }
    val pct = Math.round(progreso * 100)
    Box(
        modifier.size(tam).semantics { contentDescription = if (completo) "Día cerrado" else "$pct por ciento $etiqueta" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val m = sello.value
            val g = grosor.toPx()
            val r = (size.minDimension - g) / 2
            val c = center
            // el aro: se desvanece mientras sale el sello
            val aro = (1f - m * 1.4f).coerceIn(0f, 1f)
            if (aro > 0f) {
                drawCircle(Colores.Panel3.copy(alpha = aro), r, c, style = Stroke(g))
                val barrido = 360f * arco.value.coerceIn(0f, 1f)
                if (barrido > 0.5f) {
                    drawArc(
                        Colores.Egeo.copy(alpha = aro), -90f, barrido, false,
                        topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2, r * 2),
                        style = Stroke(g, cap = StrokeCap.Round),
                    )
                }
            }
            // el sello
            if (m > 0.001f) {
                val forma = Formas.sello.asCubics(m.coerceIn(0f, 1f))
                val radio = (size.minDimension / 2) * (0.55f + 0.45f * m)
                drawPath(forma.enRuta(c, radio, giroGrados = -20f + 40f * m, ruta = ruta), Colores.Egeo.copy(alpha = m.coerceIn(0f, 1f)))
            }
        }
        AnimatedContent(
            targetState = completo,
            transitionSpec = {
                (scaleIn(Muelles.rebote(), initialScale = 0.4f) + fadeIn(tween(160, 120)))
                    .togetherWith(scaleOut(Muelles.efectoRapido(), targetScale = 0.7f) + fadeOut(tween(100)))
            },
            label = "centro",
        ) { lleno ->
            if (lleno) {
                Icono(Iconos.hecho, Colores.SobreEgeo, tam = tam * 0.34f)
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Contador(pct, cifras((tam.value * 0.21f).sp), formato = { "$it %" })
                    BasicText(etiqueta, style = texto(12.sp, Colores.Gris))
                }
            }
        }
    }
}

/** Una forma rellena (círculo → galleta) para decorar: el sello de «todo hecho» en grande. */
@Composable
fun Sello(m: Float, color: Color, modifier: Modifier = Modifier, giro: Float = 0f) {
    val ruta = remember { Path() }
    Canvas(modifier) { dibujarSello(m, color, giro, ruta) }
}

fun DrawScope.dibujarSello(m: Float, color: Color, giro: Float, ruta: Path) {
    val forma = Formas.sello.asCubics(m.coerceIn(0f, 1f))
    drawPath(forma.enRuta(center, size.minDimension / 2, giro, ruta), color)
}
