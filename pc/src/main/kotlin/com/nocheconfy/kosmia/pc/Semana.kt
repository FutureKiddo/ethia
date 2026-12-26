package com.nocheconfy.kosmia.pc

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Estadisticas
import com.nocheconfy.kosmia.logica.Frecuencia
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.ui.Calculos
import com.nocheconfy.kosmia.ui.Textos
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Iconos
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters

/**
 * SEMANA Y AÑO: la semana de cada hábito en grande (con lo que llevaste cada día), tus mejores días y tu medio año
 * cuadro a cuadro, todo en una pantalla. Con ← y → se cambia de semana.
 */
@Composable
fun PaginaSemana(e: Estado, anchura: Anchura) {
    val libro = e.libro
    val hoy = e.hoy()
    var atras by remember { mutableIntStateOf(0) }
    val lunes = Calculos.lunes(hoy).minusWeeks(atras.toLong())
    val domingo = lunes.plusDays(6)
    val r = remember(libro, lunes) { Calculos.resumen(libro, lunes, domingo, hoy) }
    val porDia = remember(libro, hoy) { Estadisticas.porDiaDeLaSemana(libro, hoy.minusDays(90), hoy) }
    val mejores = Calculos.mejoresDias(porDia)
    val medioAno = remember(libro, hoy) { Calculos.diasCerrados(libro, hoy.minusDays(182), hoy) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item("cab") {
            // los cuatro datos van en la cabecera, a la derecha del título (así la semana y el medio año caben enteros)
            Row(verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f)) {
                    BasicText(if (atras == 0) "Tu semana" else "Otra semana", style = titulo(56.sp))
                    Spacer(Modifier.height(10.dp))
                    BasicText(Textos.rangoSemana(lunes), style = texto(16.sp, Colores.Tinta2))
                }
                Cifra("${r.porcentaje} %", "cumplido")
                Cifra("${r.hechos}", if (atras == 0) "esta semana" else "esa semana", extra = "/${r.tocaban}")
                Cifra("${r.mejorRacha}", "tu mejor racha")
                Cifra("$medioAno", "días redondos")
                Spacer(Modifier.width(26.dp))
                Column(horizontalAlignment = Alignment.End) {
                    Row {
                        BotonRedondo(Iconos.izquierda) { atras++ }
                        Spacer(Modifier.width(8.dp))
                        BotonRedondo(Iconos.derecha, fondo = if (atras == 0) Colores.Panel else Colores.Panel2, tinta = if (atras == 0) Colores.Apagado else Colores.Tinta) { if (atras > 0) atras-- }
                    }
                    Spacer(Modifier.height(8.dp))
                    Teclas("←", "→")
                }
            }
        }
        item("centro") {
            Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Rejilla(e, lunes, Modifier.weight(1f))
                if (anchura != Anchura.ESTRECHA) MejoresDias(porDia, mejores, Modifier.width(330.dp))
            }
        }
        item("ano") { MedioAno(e, Modifier.padding(top = 12.dp)) }
    }
}

/** La semana de cada hábito: un cuadro por día con lo que llevaste dentro («6/8», «35′»). */
@Composable
private fun Rejilla(e: Estado, lunes: LocalDate, modifier: Modifier) {
    val libro = e.libro
    val hoy = e.hoy()
    Column(modifier.panel(28.dp).padding(horizontal = 24.dp, vertical = 20.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(210.dp))
            (0..6).forEach { i ->
                val d = lunes.plusDays(i.toLong())
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText(d.dayOfWeek.getDisplayName(TextStyle.SHORT, Textos.es).take(3).replaceFirstChar { it.titlecase(Textos.es) }, style = fuerte(13.sp, if (d == hoy) Colores.Tinta else Colores.Gris2))
                    BasicText("${d.dayOfMonth}", style = cifras(15.sp, if (d == hoy) Colores.Egeo else Colores.Gris))
                }
            }
        }
        libro.activos.forEach { h ->
            val fila = Calculos.semanaDe(libro, h, lunes, hoy)
            Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.width(210.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconoHabito(h.icono, false, 30.dp, Colores.Panel2)
                    Spacer(Modifier.width(10.dp))
                    BasicText(h.nombre, style = fuerte(14.sp, Colores.Tinta2), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                fila.forEachIndexed { i, p ->
                    val d = lunes.plusDays(i.toLong())
                    val v = libro.valor(h.id, d)
                    Box(Modifier.weight(1f).padding(horizontal = 4.dp), contentAlignment = Alignment.Center) {
                        if (p != null) Box(
                            Modifier.fillMaxWidth().height(34.dp).clip(RoundedCornerShape(10.dp)).background(colorDe(p))
                                .then(if (d == hoy) Modifier.border(1.5.dp, Colores.Tinta.copy(alpha = 0.55f), RoundedCornerShape(10.dp)) else Modifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            val dentro = when {
                                p < 0f || d.isAfter(hoy) -> null
                                h.tipo == Habito.Tipo.CANTIDAD && p < 0.999f && v > 0 -> "$v/${h.meta}"
                                h.tipo == Habito.Tipo.TIEMPO && p < 0.999f && v > 0 -> "$v′"
                                else -> null
                            }
                            if (dentro != null) BasicText(dentro, style = cifras(13.sp, if (p >= 0.5f) Colores.Tinta else Colores.Tinta2))
                        }
                    }
                }
            }
        }
        Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Leyenda(Colores.Egeo, "hecho"); Leyenda(Colores.EgeoMedio, "más de la mitad"); Leyenda(Colores.EgeoHondo, "algo"); Leyenda(Colores.Panel3, "nada")
            Spacer(Modifier.weight(1f))
            BasicText("Los huecos: ese día no tocaba", style = texto(13.sp, Colores.Gris2))
        }
    }
}

@Composable
private fun Leyenda(c: Color, t: String) {
    Box(Modifier.size(12.dp).clip(RoundedCornerShape(4.dp)).background(c))
    Spacer(Modifier.width(7.dp))
    BasicText(t, style = texto(13.sp, Colores.Gris))
    Spacer(Modifier.width(18.dp))
}

/** Qué días de la semana se te dan mejor (últimos tres meses), en barras. */
@Composable
private fun MejoresDias(porDia: FloatArray, mejores: List<Int>, modifier: Modifier) {
    val nombres = listOf("lunes", "martes", "miércoles", "jueves", "viernes", "sábados", "domingos")
    Column(modifier.panel(28.dp).padding(24.dp)) {
        BasicText("Tus mejores días", style = titulo(24.sp))
        Spacer(Modifier.height(6.dp))
        BasicText(if (mejores.isEmpty()) "Aún no hay datos" else "Los " + mejores.joinToString(" y ") { nombres[it] } + ", en los últimos tres meses", style = texto(14.sp, Colores.Gris))
        Spacer(Modifier.height(20.dp))
        Row(Modifier.fillMaxWidth().height(262.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
            porDia.forEachIndexed { i, v ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BasicText("${Math.round(v * 100)}", style = cifras(12.sp, if (i in mejores) Colores.Egeo else Colores.Gris2))
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.width(30.dp).height((200 * v).coerceAtLeast(6f).dp).clip(RoundedCornerShape(9.dp)).background(if (i in mejores) Colores.Egeo else Colores.Panel3))
                    Spacer(Modifier.height(8.dp))
                    BasicText(Frecuencia.INICIALES[i], style = fuerte(13.sp, if (i in mejores) Colores.Tinta else Colores.Gris))
                }
            }
        }
    }
}

/** Tu medio año en días, a lo ancho: una columna por semana; cuanto más lleno, más hiciste. */
@Composable
private fun MedioAno(e: Estado, modifier: Modifier) {
    val libro = e.libro
    val hoy = e.hoy()
    val semanas = 27
    val primerLunes = hoy.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks((semanas - 1).toLong())
    val valores = remember(libro, hoy) {
        (0 until semanas * 7).map { i ->
            val d = primerLunes.plusDays(i.toLong())
            if (d.isAfter(hoy)) null else com.nocheconfy.kosmia.logica.Progreso.dia(libro, d).let { if (it.total == 0) -1f else it.anillo }
        }
    }
    val redondos = remember(libro, hoy) { Calculos.diasCerrados(libro, primerLunes, hoy) }
    // tu mejor mes: el de más hecho de media (de los que tienen al menos una semana dentro)
    val mejorMes = remember(valores) {
        (0 until semanas * 7).mapNotNull { i -> valores[i]?.takeIf { it >= 0f }?.let { primerLunes.plusDays(i.toLong()) to it } }
            .groupBy { it.first.withDayOfMonth(1) }.filter { it.value.size >= 7 }
            .mapValues { (_, l) -> l.sumOf { it.second.toDouble() } / l.size }.maxByOrNull { it.value }
    }
    Row(modifier.fillMaxWidth().panel(28.dp).padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        BasicText("Medio año", style = titulo(24.sp))
        Spacer(Modifier.height(16.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val hueco = 5.dp
            val lado = ((maxWidth - 28.dp - hueco * (semanas - 1)) / semanas).coerceAtMost(24.dp)
            Column {
                Row {
                    Column(Modifier.width(28.dp), verticalArrangement = Arrangement.spacedBy(hueco)) {
                        (0..6).forEach { d -> Box(Modifier.height(lado), contentAlignment = Alignment.CenterStart) { if (d % 2 == 0) BasicText(Frecuencia.INICIALES[d], style = texto(11.sp, Colores.Gris2)) } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(hueco)) {
                        repeat(semanas) { s ->
                            Column(verticalArrangement = Arrangement.spacedBy(hueco)) {
                                repeat(7) { d ->
                                    val p = valores[s * 7 + d]
                                    Box(Modifier.size(lado).clip(RoundedCornerShape(lado * 0.26f)).background(if (p == null) Color.Transparent else colorDe(p)))
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.padding(start = 28.dp)) {
                    repeat(semanas) { s ->
                        val l = primerLunes.plusWeeks(s.toLong())
                        Box(Modifier.width(lado + if (s < semanas - 1) hueco else 0.dp)) {
                            if (l.dayOfMonth <= 7) BasicText(l.month.getDisplayName(TextStyle.SHORT, Textos.es).trimEnd('.'), style = texto(12.sp, Colores.Gris), maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
      }
      Spacer(Modifier.width(24.dp))
      Column(Modifier.width(250.dp)) {
          BasicText("$redondos", style = cifras(52.sp))
          BasicText("días con todo hecho", style = texto(14.sp, Colores.Gris))
          if (mejorMes != null) {
              Spacer(Modifier.height(18.dp))
              BasicText(mejorMes.key.month.getDisplayName(TextStyle.FULL_STANDALONE, Textos.es).replaceFirstChar { it.titlecase(Textos.es) }, style = titulo(26.sp, Colores.Egeo))
              BasicText("tu mejor mes, con un ${Math.round(mejorMes.value * 100)} % de media", style = texto(14.sp, Colores.Gris))
          }
      }
    }
}

/** Un dato de la cabecera: la cifra grande y debajo qué es. */
@Composable
private fun Cifra(cifra: String, que: String, extra: String? = null) {
    Column(Modifier.padding(start = 30.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            BasicText(cifra, style = cifras(36.sp))
            if (extra != null) BasicText(extra, Modifier.padding(start = 2.dp, bottom = 3.dp), style = cifras(18.sp, Colores.Gris))
        }
        BasicText(que, style = texto(13.sp, Colores.Gris))
    }
}
