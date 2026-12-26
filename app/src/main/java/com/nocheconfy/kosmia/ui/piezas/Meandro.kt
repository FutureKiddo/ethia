package com.nocheconfy.kosmia.ui.piezas

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Curvas
import com.nocheconfy.kosmia.ui.tema.LocalMenosMovimiento

/**
 * La racha dibujada como un meandro griego: una «llave» por día. Las llaves de los días cerrados se
 * dibujan solas, una detrás de otra (como si una pluma trazara la greca), en Egeo; las demás, apagadas.
 */
@Composable
fun MeandroRacha(dias: List<Boolean>, modifier: Modifier = Modifier, alto: Dp = 18.dp, color: Color = Colores.Egeo, apagado: Color = Colores.Apagado) {
    val menos = LocalMenosMovimiento.current
    val n = dias.size
    val llenas = dias.count { it }
    val t = remember { Animatable(if (menos) n.toFloat() else 0f) }
    val antes = remember { mutableStateOf(dias) }
    LaunchedEffect(dias) {
        if (menos) { t.snapTo(n.toFloat()); antes.value = dias; return@LaunchedEffect }
        // si se acaba de cerrar un día, solo se traza esa llave
        val nueva = dias.indices.firstOrNull { dias[it] && !antes.value.getOrElse(it) { false } }
        if (t.value >= n && nueva != null) t.snapTo(nueva.toFloat())
        antes.value = dias
        val falta = (n - t.value).coerceAtLeast(0f)
        t.animateTo(n.toFloat(), tween((220 * falta).toInt().coerceAtLeast(1), easing = Curvas.normal))
    }
    val ruta = remember { Path() }
    val trozo = remember { Path() }
    val medida = remember { PathMeasure() }
    // cada llave ocupa 18 de ancho con 9 de hueco (como en el diseño): 27 por llave
    Canvas(
        modifier
            .height(alto)
            .width(alto * (n * 27f - 9f) / 18f)
            .semantics { contentDescription = "Últimos $n días: $llenas cerrados" }
    ) {
        val u = size.height / 18f
        val grosor = 1.9f * u * 1.2f
        dias.forEachIndexed { i, hecho ->
            val x0 = i * 27f * u
            ruta.reset()
            ruta.moveTo(x0 + 1.5f * u, 16.5f * u)
            ruta.lineTo(x0 + 1.5f * u, 1.5f * u)
            ruta.lineTo(x0 + 16.5f * u, 1.5f * u)
            ruta.lineTo(x0 + 16.5f * u, 11.5f * u)
            ruta.lineTo(x0 + 7.5f * u, 11.5f * u)
            ruta.lineTo(x0 + 7.5f * u, 6.5f * u)
            ruta.lineTo(x0 + 12f * u, 6.5f * u)
            val estilo = Stroke(grosor, cap = StrokeCap.Round, join = StrokeJoin.Round)
            drawPath(ruta, apagado, style = estilo)
            if (hecho) {
                val p = (t.value - i).coerceIn(0f, 1f)
                if (p > 0f) {
                    medida.setPath(ruta, false)
                    trozo.reset()
                    medida.getSegment(0f, medida.length * p, trozo, true)
                    drawPath(trozo, color, style = estilo)
                }
            }
        }
    }
}
