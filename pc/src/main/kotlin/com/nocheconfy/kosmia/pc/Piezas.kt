package com.nocheconfy.kosmia.pc

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.HoyHabito
import com.nocheconfy.kosmia.ui.Calculos
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos

/**
 * Algo que se pulsa con el ratón: mano al pasar por encima, el clic normal (al soltar, como en Windows) y, si se
 * pide, el clic derecho aparte, con el punto de la ventana donde se hizo (para abrir ahí el menú).
 */
fun Modifier.clicable(alDerecho: ((Offset) -> Unit)? = null, alPulsar: () -> Unit): Modifier = composed {
    val fuente = remember { MutableInteractionSource() }
    val origen = remember { floatArrayOf(0f, 0f) }
    val derecho by rememberUpdatedState(alDerecho)
    pointerHoverIcon(PointerIcon.Hand)
        .then(
            if (alDerecho == null) Modifier
            else Modifier
                .onGloballyPositioned { val r = it.boundsInWindow(); origen[0] = r.left; origen[1] = r.top }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) {
                                val p = e.changes.first().position
                                derecho?.invoke(Offset(origen[0] + p.x, origen[1] + p.y))
                            }
                        }
                    }
                },
        )
        .clickable(fuente, indication = null, onClick = alPulsar)
}

/** Si el ratón está encima (o, en las capturas, si se pide con [forzado]). */
@Composable
fun encima(forzado: Boolean = false): Pair<Modifier, Boolean> {
    val fuente = remember { MutableInteractionSource() }
    val si by fuente.collectIsHoveredAsState()
    return Modifier.hoverable(fuente) to (si || forzado)
}

/** Una tecla dibujada («Ctrl», «N», «Espacio»): los atajos se ven donde se usan. */
@Composable
fun Tecla(t: String, modifier: Modifier = Modifier, fondo: Color = Colores.Panel3, tinta: Color = Colores.Gris) {
    Box(modifier.height(22.dp).clip(RoundedCornerShape(6.dp)).background(fondo).padding(horizontal = 7.dp), contentAlignment = Alignment.Center) {
        BasicText(t, style = fuerte(11.sp, tinta))
    }
}

@Composable
fun Teclas(vararg t: String, fondo: Color = Colores.Panel3, tinta: Color = Colores.Gris) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) { t.forEach { Tecla(it, fondo = fondo, tinta = tinta) } }
}

/** Una etiqueta redonda («Tarde · 18:00»). */
@Composable
fun Etiqueta(t: String, modifier: Modifier = Modifier, fondo: Color = Colores.Panel2, tinta: Color = Colores.Tinta2, icono: ImageVector? = null) {
    Row(modifier.height(34.dp).clip(CircleShape).background(fondo).padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icono != null) { Icono(icono, tinta, tam = 16.dp); Spacer(Modifier.width(7.dp)) }
        BasicText(t, style = fuerte(14.sp, tinta), maxLines = 1)
    }
}

/** El botón de Kosmia: una píldora; la principal, en Egeo. Con su atajo dentro si lo tiene. */
@Composable
fun Boton(
    t: String, modifier: Modifier = Modifier, icono: ImageVector? = null, principal: Boolean = false, tecla: String? = null,
    tinta: Color? = null, alto: Dp = 48.dp, alPulsar: () -> Unit = {},
) {
    val (hover, si) = encima()
    val fondo by animateColorAsState(
        when {
            principal -> if (si) Color(0xFF86DCE4) else Colores.Egeo
            else -> if (si) Colores.Panel3 else Colores.Panel2
        },
    )
    val color = tinta ?: if (principal) Colores.SobreEgeo else Colores.Tinta
    Row(
        modifier.height(alto).clip(CircleShape).background(fondo).then(hover).clicable(alPulsar = alPulsar).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center,
    ) {
        if (icono != null) { Icono(icono, color, tam = 19.dp); Spacer(Modifier.width(9.dp)) }
        BasicText(t, style = fuerte(15.sp, color), maxLines = 1)
        if (tecla != null) {
            Spacer(Modifier.width(10.dp))
            Tecla(tecla, fondo = if (principal) Colores.SobreEgeo.copy(alpha = 0.14f) else Colores.Panel, tinta = if (principal) Colores.SobreEgeo.copy(alpha = 0.7f) else Colores.Gris)
        }
    }
}

/** Un botón redondo con solo un icono. */
@Composable
fun BotonRedondo(icono: ImageVector, modifier: Modifier = Modifier, tam: Dp = 44.dp, fondo: Color = Colores.Panel2, tinta: Color = Colores.Tinta, alPulsar: () -> Unit = {}) {
    val (hover, si) = encima()
    Box(
        modifier.size(tam).clip(CircleShape).background(if (si && fondo == Colores.Panel2) Colores.Panel3 else fondo).then(hover).clicable(alPulsar = alPulsar),
        contentAlignment = Alignment.Center,
    ) { Icono(icono, tinta, tam = tam * 0.45f) }
}

/** El aro de hoy: cuánto llevas del día (cuenta lo hecho a medias). */
@Composable
fun Anillo(progreso: Float, modifier: Modifier = Modifier, tam: Dp = 150.dp, grosor: Dp = 12.dp, etiqueta: String = "del día") {
    val p by animateFloatAsState(progreso)
    Box(modifier.size(tam), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val g = grosor.toPx()
            val lado = size.minDimension - g
            val esquina = Offset((size.width - lado) / 2, (size.height - lado) / 2)
            drawArc(Colores.Panel3, 0f, 360f, false, esquina, Size(lado, lado), style = Stroke(g))
            drawArc(Colores.Egeo, -90f, 360f * p, false, esquina, Size(lado, lado), style = Stroke(g, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText("${Math.round(progreso * 100)} %", style = cifras((tam.value * 0.26f).sp))
            BasicText(etiqueta, style = texto((tam.value * 0.09f).coerceAtLeast(12f).sp, Colores.Tinta2))
        }
    }
}

/** La greca de los últimos días: una llave de meandro por día, encendida si cerraste el día. */
@Composable
fun Greca(dias: List<Boolean>, alto: Dp = 18.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(alto * 0.45f)) {
        dias.forEach { Icono(Iconos.meandro, if (it) Colores.Egeo else Colores.Apagado, tam = alto) }
    }
}

@Composable
fun IconoHabito(clave: String, hecho: Boolean, tam: Dp = 40.dp, fondo: Color = Colores.Panel2) {
    Box(Modifier.size(tam).clip(CircleShape).background(fondo), contentAlignment = Alignment.Center) {
        Icono(Iconos.deHabito(clave), if (hecho) Colores.Egeo else Colores.Gris, tam = tam * 0.5f)
    }
}

/** Un título de sección («Mañana»), con un dato a la derecha si hace falta. */
@Composable
fun Seccion(t: String, modifier: Modifier = Modifier, dato: String? = null) {
    Row(modifier.fillMaxWidth().padding(top = 18.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(t, Modifier.weight(1f), style = fuerte(16.sp, Colores.Gris))
        if (dato != null) BasicText(dato, style = texto(13.sp, Colores.Gris2))
    }
}

/**
 * Una fila de hábito para el ratón: un clic en el botón lo marca (o suma), un clic en el resto la elige, el
 * clic derecho abre su menú. La elegida (flechas del teclado) lleva un borde de Egeo y su atajo a la vista.
 */
@Composable
fun FilaHabito(
    hh: HoyHabito, subtitulo: String, modifier: Modifier = Modifier, elegida: Boolean = false, forzarEncima: Boolean = false,
    alElegir: () -> Unit = {}, alTocar: () -> Unit = {}, alMenu: (Offset) -> Unit = {},
) {
    val h = hh.habito
    val (hover, si) = encima(forzarEncima)
    val relleno by animateFloatAsState(if (hh.hecho) 1f else hh.progreso)
    Box(
        modifier.fillMaxWidth().height(68.dp).clip(RoundedCornerShape(22.dp))
            .background(if (si && !hh.hecho) Colores.Panel2 else Colores.Panel)
            .then(if (elegida) Modifier.border(2.dp, Colores.Egeo.copy(alpha = 0.75f), RoundedCornerShape(22.dp)) else Modifier)
            .then(hover).clicable(alDerecho = alMenu, alPulsar = alElegir),
    ) {
        // lo hecho tiñe la fila de mar (a medias, hasta donde llevas)
        if (relleno > 0f && h.tipo != Habito.Tipo.DEJAR) Box(Modifier.fillMaxHeight().fillMaxWidth(relleno).background(Colores.EgeoNoche))
        if (h.tipo == Habito.Tipo.DEJAR && hh.hecho) Box(Modifier.fillMaxSize().background(Colores.EgeoNoche.copy(alpha = 0.55f)))
        Row(Modifier.fillMaxSize().padding(start = 14.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconoHabito(h.icono, hh.hecho, 42.dp, if (hh.hecho) Colores.EgeoNoche.copy(alpha = 0.4f).compositeOver(Colores.Panel2) else Colores.Panel2)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                BasicText(h.nombre, style = fuerte(16.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                BasicText(subtitulo, style = texto(13.sp, Colores.Gris), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (elegida || si) {
                Tecla(if (h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO) (if (hh.hecho) "Espacio" else "+") else "Espacio", fondo = Colores.Panel3)
                Spacer(Modifier.width(10.dp))
            }
            BotonFila(hh, alTocar)
        }
    }
}

/** El botón de la derecha de una fila: el círculo de hecho, el «+» de cantidades y tiempos, o los días sin. */
@Composable
fun BotonFila(hh: HoyHabito, alTocar: () -> Unit) {
    val h = hh.habito
    val (hover, si) = encima()
    when {
        h.tipo == Habito.Tipo.DEJAR -> Box(
            Modifier.size(44.dp).clip(CircleShape).border(2.dp, Colores.EgeoMedio, CircleShape).then(hover).clicable(alPulsar = alTocar),
            contentAlignment = Alignment.Center,
        ) { BasicText("${hh.racha}", style = cifras(16.sp)) }
        hh.hecho -> Box(Modifier.size(44.dp).clip(CircleShape).background(Colores.Egeo).then(hover).clicable(alPulsar = alTocar), contentAlignment = Alignment.Center) {
            Icono(Iconos.hecho, Colores.SobreEgeo, tam = 24.dp)
        }
        h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO -> Box(
            Modifier.height(44.dp).width(64.dp).clip(CircleShape).background(if (si) Colores.Apagado else Colores.Panel3).then(hover).clicable(alPulsar = alTocar),
            contentAlignment = Alignment.Center,
        ) { BasicText("+${Calculos.paso(h)}", style = cifras(17.sp)) }
        else -> Box(Modifier.size(44.dp).clip(CircleShape).background(if (si) Colores.Apagado else Colores.Panel3).then(hover).clicable(alPulsar = alTocar), contentAlignment = Alignment.Center) {
            if (si) Icono(Iconos.hecho, Colores.Gris, tam = 22.dp)
        }
    }
}

/** Mezcla un color con transparencia sobre otro (para teñir sin que se vea lo de detrás). */
fun Color.compositeOver(fondo: Color): Color {
    val a = alpha
    return Color(red * a + fondo.red * (1 - a), green * a + fondo.green * (1 - a), blue * a + fondo.blue * (1 - a), 1f)
}

/** Un dato grande con su explicación debajo («70 % · cumplido»). */
@Composable
fun Dato(cifra: String, que: String, modifier: Modifier = Modifier, extra: String? = null, alto: Dp = 108.dp, tam: Int = 40) {
    Column(modifier.height(alto).panel(24.dp).padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.Center) {
        Row(verticalAlignment = Alignment.Bottom) {
            BasicText(cifra, style = cifras(tam.sp))
            if (extra != null) BasicText(extra, Modifier.padding(start = 2.dp, bottom = 3.dp), style = cifras((tam * 0.5f).sp, Colores.Gris))
        }
        Spacer(Modifier.height(4.dp))
        BasicText(que, style = texto(14.sp, Colores.Gris))
    }
}

/** El color de un cuadro según lo hecho ese día (como la semana del móvil). */
fun colorDe(p: Float?): Color = when {
    p == null -> Color.Transparent
    p < 0f -> Colores.Panel2
    p >= 0.999f -> Colores.Egeo
    p >= 0.5f -> Colores.EgeoMedio
    p > 0f -> Colores.EgeoHondo
    else -> Colores.Panel3
}
