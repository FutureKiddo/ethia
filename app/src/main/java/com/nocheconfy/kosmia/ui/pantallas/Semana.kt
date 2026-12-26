package com.nocheconfy.kosmia.ui.pantallas

import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Estadisticas
import com.nocheconfy.kosmia.logica.Frecuencia
import com.nocheconfy.kosmia.logica.Libro
import com.nocheconfy.kosmia.logica.Progreso
import com.nocheconfy.kosmia.ui.Ambiente
import com.nocheconfy.kosmia.ui.Calculos
import com.nocheconfy.kosmia.ui.Textos
import com.nocheconfy.kosmia.ui.piezas.Segmentado
import com.nocheconfy.kosmia.ui.piezas.panel
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Contador
import com.nocheconfy.kosmia.ui.tema.Curvas
import com.nocheconfy.kosmia.ui.tema.LocalMenosMovimiento
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.cifras
import com.nocheconfy.kosmia.ui.tema.entrada
import com.nocheconfy.kosmia.ui.tema.fuerte
import com.nocheconfy.kosmia.ui.tema.texto
import com.nocheconfy.kosmia.ui.tema.titulo
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** El color de un día según cuánto se hizo (0..1); -1 = futuro. */
private fun tono(p: Float): Color = when {
    p < 0f -> Colores.Panel2
    p >= 0.999f -> Colores.Egeo
    p >= 0.5f -> Colores.EgeoMedio
    p > 0f -> Colores.EgeoHondo
    else -> Colores.Panel3
}

/**
 * SEMANA Y AÑO: números que llegan contando, la semana de cada hábito (las casillas aparecen en ola),
 * medio año de días (se descubre columna a columna) y tus mejores días (las barras crecen).
 */
@Composable
fun PantallaSemana(amb: Ambiente) {
    val libro by amb.acc.libro.collectAsState()
    val hoy = amb.acc.hoy()
    var modo by rememberSaveable { mutableIntStateOf(0) }
    val lunes = Calculos.lunes(hoy)
    val desde = if (modo == 0) lunes else hoy.withDayOfMonth(1)
    val hasta = if (modo == 0) lunes.plusDays(6) else hoy.withDayOfMonth(hoy.lengthOfMonth())
    val r = remember(libro, modo) { Calculos.resumen(libro, desde, hasta, hoy) }
    val recien = recienAbierta()

    LazyColumn(Modifier.fillMaxSize(), contentPadding = rellenoPagina(abajo = 40.dp)) {
        // el selector va arriba, junto a la flecha: así el título tiene todo el ancho (con letra grande no se pisan)
        item("cabecera") {
            Cabecera(amb, Modifier.entrada(0, recien)) { Segmentado(listOf("Semana", "Mes"), modo, Modifier.width(156.dp)) { modo = it } }
        }
        item("titulo") {
            Row(Modifier.fillMaxWidth().entrada(1, recien), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    AnimatedContent(modo, label = "titulo", transitionSpec = { (slideInVertically(Muelles.espacial(IntOffset.VisibilityThreshold)) { it / 2 } + fadeIn()) togetherWith fadeOut(tween(100)) }) { m ->
                        BasicText(if (m == 0) "Tu semana" else "Tu mes", Modifier.semantics { heading() }, style = titulo(44.sp))
                    }
                    BasicText(if (modo == 0) Textos.rangoSemana(lunes) else Textos.mes(hoy), style = texto(15.sp, Colores.Gris))
                }
            }
        }
        item("datos") {
            Row(Modifier.fillMaxWidth().padding(top = 18.dp).entrada(2, recien), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Dato(r.porcentaje, "cumplido", Modifier.weight(1f)) { "$it %" }
                Column(Modifier.weight(1f).panel(radio = 22.dp).padding(16.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Contador(r.hechos, cifras(30.sp))
                        // el total, más pequeño: «16/23» entero a 30 no cabe en un tercio del ancho
                        BasicText("/${r.tocaban}", Modifier.padding(start = 2.dp, bottom = 4.dp), style = cifras(18.sp, Colores.Gris), maxLines = 1)
                    }
                    BasicText(if (modo == 0) "esta semana" else "este mes", style = texto(12.sp, Colores.Gris))
                }
                Dato(r.mejorRacha, "mejor racha", Modifier.weight(1f)) { "$it" }
            }
        }
        item("rejilla") {
            AnimatedContent(modo, Modifier.padding(top = 10.dp).entrada(3, recien), label = "rejilla", transitionSpec = { fadeIn(tween(220, 80)) togetherWith fadeOut(tween(120)) }) { m ->
                if (m == 0) RejillaSemana(libro, lunes, hoy) else CalendarioMes(libro, hoy)
            }
        }
        item("medio") { MedioAno(libro, hoy, Modifier.padding(top = 10.dp).entrada(4, recien)) }
        item("mejores") { MejoresDias(libro, hoy, Modifier.padding(top = 10.dp).entrada(5, recien)) }
    }
}

@Composable
private fun Dato(valor: Int, que: String, modifier: Modifier = Modifier, formato: (Int) -> String) {
    Column(modifier.panel(radio = 22.dp).padding(16.dp)) {
        Contador(valor, cifras(30.sp), formato = formato)
        BasicText(que, style = texto(12.sp, Colores.Gris), maxLines = 1)
    }
}

/** Una casilla que aparece con un saltito tras [retardo] ms (la ola). */
@Composable
private fun Casilla(color: Color, retardo: Int, modifier: Modifier = Modifier, tam: Dp = 24.dp, radio: Dp = 7.dp) {
    val menos = LocalMenosMovimiento.current
    val e = remember { Animatable(if (menos) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (menos) return@LaunchedEffect
        delay(retardo.toLong())
        e.animateTo(1f, Muelles.rebote())
    }
    Canvas(modifier.size(tam)) {
        val s = e.value.coerceAtLeast(0f)
        val lado = size.minDimension * s
        if (lado <= 0f) return@Canvas
        val o = Offset((size.width - lado) / 2, (size.height - lado) / 2)
        drawRoundRect(color, o, Size(lado, lado), CornerRadius(radio.toPx() * s))
    }
}

/** Cada hábito con sus 7 días. */
@Composable
private fun RejillaSemana(libro: Libro, lunes: LocalDate, hoy: LocalDate) {
    val filas = remember(libro, lunes) { libro.activos.map { it to Calculos.semanaDe(libro, it, lunes, hoy) } }
    val hoyCol = ChronoUnit.DAYS.between(lunes, hoy).toInt()
    Column(Modifier.fillMaxWidth().panel().padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.weight(1f))
            Frecuencia.INICIALES.forEachIndexed { i, l ->
                BasicText(l, Modifier.width(30.dp), style = (if (i == hoyCol) fuerte(12.sp) else texto(12.sp, Colores.Gris)).copy(textAlign = TextAlign.Center))
            }
        }
        Spacer(Modifier.height(8.dp))
        if (filas.isEmpty()) BasicText("Sin hábitos todavía.", style = texto(14.sp, Colores.Gris))
        filas.forEachIndexed { f, (h, dias) ->
            Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicText(h.nombre, Modifier.weight(1f).padding(end = 6.dp), style = fuerte(13.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                dias.forEachIndexed { c, p ->
                    Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
                        if (p != null) Casilla(tono(p), (f + c) * 28, Modifier.semantics { contentDescription = "${h.nombre}, ${Frecuencia.INICIALES[c]}" })
                        else Spacer(Modifier.size(24.dp))
                    }
                }
            }
        }
    }
}

/** El mes en casillas (todos los hábitos juntos). */
@Composable
private fun CalendarioMes(libro: Libro, hoy: LocalDate) {
    val primero = hoy.withDayOfMonth(1)
    val dias = hoy.lengthOfMonth()
    val anillos = remember(libro, primero) {
        (1..dias).map { n -> val d = primero.withDayOfMonth(n); if (d.isAfter(hoy)) -1f else Progreso.dia(libro, d).let { if (it.total == 0) 0f else it.anillo } }
    }
    val hueco = primero.dayOfWeek.value - 1
    val filas = (hueco + dias + 6) / 7
    Column(Modifier.fillMaxWidth().panel().padding(18.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Frecuencia.INICIALES.forEach { BasicText(it, Modifier.weight(1f), style = texto(12.sp, Colores.Gris).copy(textAlign = TextAlign.Center)) }
        }
        Spacer(Modifier.height(8.dp))
        repeat(filas) { f ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                repeat(7) { c ->
                    val n = f * 7 + c - hueco + 1
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (n in 1..dias) Casilla(tono(anillos[n - 1]), (f + c) * 24, tam = 32.dp, radio = 10.dp)
                    }
                }
            }
        }
    }
}

/** Medio año: 26 semanas × 7 días. Se descubre de izquierda a derecha. */
@Composable
private fun MedioAno(libro: Libro, hoy: LocalDate, modifier: Modifier = Modifier) {
    val menos = LocalMenosMovimiento.current
    val inicio = Calculos.lunes(hoy).minusWeeks(25)
    val valores = remember(libro, hoy) {
        (0 until 26 * 7).map { i -> val d = inicio.plusDays(i.toLong()); if (d.isAfter(hoy)) -1f else Progreso.dia(libro, d).let { if (it.total == 0) 0f else it.anillo } }
    }
    val cerrados = valores.count { it >= 0.999f }
    val t = remember { Animatable(if (menos) 26f else 0f) }
    LaunchedEffect(Unit) { if (!menos) { delay(250); t.animateTo(26f, tween(1100, easing = Curvas.normal)) } }
    val meses = remember(inicio) {
        (0 until 26).mapNotNull { w -> val d = inicio.plusWeeks(w.toLong()); if (d.dayOfMonth <= 7) w to d.month.getDisplayName(java.time.format.TextStyle.SHORT, Textos.es).take(3) else null }
    }
    Column(modifier.fillMaxWidth().panel().padding(18.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            BasicText("Medio año", Modifier.weight(1f), style = fuerte(17.sp))
            BasicText("$cerrados días con todo hecho", style = texto(13.sp, Colores.Gris))
        }
        Spacer(Modifier.height(14.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val hueco = 2.5.dp
            val lado = minOf((maxWidth - hueco * 25) / 26, (110.dp - hueco * 6) / 7)
            val x0 = (maxWidth - (lado * 26 + hueco * 25)) / 2
            Column {
                Canvas(Modifier.fillMaxWidth().height(110.dp).semantics { contentDescription = "Medio año: $cerrados días con todo hecho" }) {
                    val h = hueco.toPx()
                    val l = lado.toPx()
                    val x = x0.toPx()
                    for (w in 0 until 26) {
                        val a = (t.value - w).coerceIn(0f, 1f)
                        if (a <= 0f) continue
                        for (d in 0 until 7) {
                            val c = tono(valores[w * 7 + d])
                            drawRoundRect(c.copy(alpha = c.alpha * a), Offset(x + w * (l + h), d * (l + h) + (1f - a) * 6f), Size(l, l), CornerRadius(l * 0.25f))
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().height(16.dp)) {
                    meses.forEach { (w, m) ->
                        BasicText(m, Modifier.offset(x = x0 + (lado + hueco) * w), style = texto(11.sp, Colores.Gris), maxLines = 1)
                    }
                }
            }
        }
    }
}

/** Qué días de la semana te salen mejor (los dos mejores en Egeo). Las barras crecen una tras otra. */
@Composable
private fun MejoresDias(libro: Libro, hoy: LocalDate, modifier: Modifier = Modifier) {
    val valores = remember(libro, hoy) { Estadisticas.porDiaDeLaSemana(libro, hoy.minusDays(90), hoy) }
    val mejores = Calculos.mejoresDias(valores)
    val nombres = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábados", "domingos")
    Column(modifier.fillMaxWidth().panel().padding(18.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            BasicText("Tus mejores días", Modifier.weight(1f), style = fuerte(17.sp))
            BasicText(if (mejores.isEmpty()) "aún sin datos" else mejores.joinToString(" y ") { nombres[it] }, style = texto(13.sp, Colores.Gris))
        }
        Spacer(Modifier.height(16.dp))
        Row(Modifier.fillMaxWidth().height(110.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
            valores.forEachIndexed { i, v -> Barrita(v, i in mejores, i * 70, Modifier.weight(1f)) }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Frecuencia.INICIALES.forEach { BasicText(it, Modifier.weight(1f), style = texto(12.sp, Colores.Gris).copy(textAlign = TextAlign.Center)) }
        }
    }
}

@Composable
private fun Barrita(v: Float, mejor: Boolean, retardo: Int, modifier: Modifier) {
    val menos = LocalMenosMovimiento.current
    val a = remember { Animatable(if (menos) v else 0f) }
    LaunchedEffect(v) { if (menos) a.snapTo(v) else { delay(retardo.toLong()); a.animateTo(v, Muelles.espacialLento()) } }
    Canvas(modifier.height(110.dp).semantics { contentDescription = "${Math.round(v * 100)} por ciento" }) {
        val alto = (size.height * a.value.coerceIn(0f, 1.05f)).coerceAtLeast(10.dp.toPx())
        drawRoundRect(if (mejor) Colores.Egeo else Colores.Panel3, Offset(0f, size.height - alto), Size(size.width, alto), CornerRadius(8.dp.toPx()))
    }
}
