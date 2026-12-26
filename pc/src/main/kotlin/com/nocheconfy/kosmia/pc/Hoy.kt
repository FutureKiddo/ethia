package com.nocheconfy.kosmia.pc

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Dia
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.HoyHabito
import com.nocheconfy.kosmia.logica.Progreso
import com.nocheconfy.kosmia.logica.Rachas
import com.nocheconfy.kosmia.logica.TextoNatural
import com.nocheconfy.kosmia.ui.Calculos
import com.nocheconfy.kosmia.ui.Textos
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos
import java.time.LocalTime

/** El cuadro de escribir (Ctrl + N lo enfoca): se escribe como se diría, «leer 20 min a las 22h». */
object FocoEscribir { val pedir = FocusRequester() }

/**
 * HOY en el PC: en una ventana ancha, tres columnas a la vez: la lista del día (como el móvil), tu día por horas y
 * cómo va la semana. En una media, las dos primeras; en una estrecha, solo la lista.
 */
@Composable
fun PaginaHoy(e: Estado, anchura: Anchura) {
    val libro = e.libro
    val fecha = e.fecha
    val dia = remember(libro, fecha) { Progreso.dia(libro, fecha) }
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(30.dp)) {
        ColumnaHoy(e, dia, Modifier.weight(1.12f))
        if (anchura != Anchura.ESTRECHA) ColumnaDia(e, dia, Modifier.weight(0.94f))
        if (anchura == Anchura.ANCHA) ColumnaSemana(e, Modifier.weight(0.8f))
    }
}

@Composable
private fun ColumnaHoy(e: Estado, dia: Dia, modifier: Modifier) {
    val libro = e.libro
    val hoy = e.fecha
    val esHoy = hoy == e.hoy()
    val semana = remember(libro, hoy) { Calculos.ultimosDias(libro, hoy, 7).map { it >= 0.999f } }
    LazyColumn(modifier.fillMaxHeight(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item("cabecera") {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            BasicText(Textos.fechaLarga(hoy), style = texto(15.sp, Colores.Gris))
                            if (!esHoy) {
                                Spacer(Modifier.width(12.dp))
                                Box(Modifier.clip(CircleShape).background(Colores.EgeoNoche).clicable { e.dia = null }.padding(horizontal = 12.dp, vertical = 5.dp)) {
                                    BasicText("Volver a hoy", style = fuerte(13.sp, Colores.Egeo))
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        BasicText(nombreDelDia(hoy, e.hoy()), style = titulo(82.sp), maxLines = 1)
                        Spacer(Modifier.height(10.dp))
                        BasicText(if (esHoy) Textos.resumenHoy(dia) else "Marca lo que hiciste y se te olvidó apuntar. Alt + → para volver.", style = texto(16.sp, Colores.Tinta2))
                        Spacer(Modifier.height(14.dp))
                        Greca(semana, 17.dp)
                    }
                    Spacer(Modifier.width(16.dp))
                    Anillo(dia.anillo, tam = 156.dp)
                }
                Spacer(Modifier.height(24.dp))
                if (esHoy) Escribir(e)
            }
        }
        dia.porMomento().forEach { (momento, lista) ->
            item("m-${momento.name}") {
                val hechos = lista.count { it.hecho }
                Seccion(if (momento == Habito.Momento.CUALQUIERA) "Cuando quieras" else momento.nombre, dato = "$hechos de ${lista.size}")
            }
            lista.forEach { hh ->
                item(hh.habito.id) {
                    FilaHabito(
                        hh, Textos.subtitulo(hh), Modifier.padding(bottom = 8.dp),
                        elegida = e.elegido == hh.habito.id, forzarEncima = e.encima == "fila:${hh.habito.id}",
                        alElegir = { e.elegido = hh.habito.id },
                        alTocar = { e.tocar(hh.habito, cuanto = Calculos.paso(hh.habito)) },
                        alMenu = { p -> e.elegido = hh.habito.id; e.menu = Menu(hh.habito.id, p) },
                    )
                }
            }
        }
    }
}

/** «Hoy», «Ayer» o el día de la semana (para lo que se mira con Alt + ←). */
fun nombreDelDia(d: java.time.LocalDate, hoy: java.time.LocalDate): String = when (d) {
    hoy -> "Hoy"
    hoy.minusDays(1) -> "Ayer"
    hoy.plusDays(1) -> "Mañana"
    else -> Textos.diaCorto(d).substringBefore(' ').replaceFirstChar { it.uppercase() }
}

/** El cuadro de escribir un hábito nuevo, con lo que Kosmia ha entendido debajo. */
@Composable
fun Escribir(e: Estado) {
    LaunchedEffect(e.pedirEscribir) { if (e.pedirEscribir > 0) runCatching { FocoEscribir.pedir.requestFocus() } }
    Column {
    Row(
        Modifier.fillMaxWidth().height(60.dp).clip(CircleShape).background(Colores.Panel).padding(start = 24.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (e.escrito.isEmpty()) BasicText("Nuevo hábito: «leer 20 min a las 22h»", style = texto(16.sp, Colores.Gris2), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicTextField(
                e.escrito, { e.escrito = it },
                Modifier.fillMaxWidth().focusRequester(FocoEscribir.pedir).onFocusChanged { e.escribiendo = it.isFocused }.onKeyEvent { k ->
                    if (k.type == KeyEventType.KeyDown && k.key == Key.Enter) { e.crear(e.escrito); true } else false
                },
                textStyle = texto(16.sp), singleLine = true, cursorBrush = SolidColor(Colores.Egeo),
            )
        }
        Spacer(Modifier.width(12.dp))
        if (e.escrito.isEmpty()) Teclas("Ctrl", "N") else Teclas("Intro")
        Spacer(Modifier.width(10.dp))
        BotonRedondo(Iconos.mas, fondo = if (e.escrito.isBlank()) Colores.Panel3 else Colores.Egeo, tinta = if (e.escrito.isBlank()) Colores.Tinta else Colores.SobreEgeo) { e.crear(e.escrito) }
    }
    // lo que ha entendido, mientras escribes (lo mismo que enseña el móvil debajo de su cuadro)
    if (e.escrito.isNotBlank()) {
        val piezas = remember(e.escrito) { runCatching { TextoNatural.leer(e.escrito.trim(), e.hoy()).piezas }.getOrDefault(emptyList()) }
        if (piezas.isNotEmpty()) {
            Row(Modifier.padding(start = 16.dp, top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                BasicText("Entiendo:", style = texto(13.sp, Colores.Gris))
                piezas.take(4).forEach { Etiqueta(it, fondo = Colores.EgeoNoche, tinta = Colores.Egeo) }
            }
        }
    }
    }
}

/** TU DÍA en una columna: lo que tiene hora, en orden, con la raya de «Ahora». Lo de «cuando quieras», arriba. */
@Composable
fun ColumnaDia(e: Estado, dia: Dia, modifier: Modifier, grande: Boolean = false) {
    val libro = e.libro
    val hoy = e.fecha
    val esHoy = hoy == e.hoy()
    val ahora = e.ahora()
    val conHora = dia.habitos.filter { Calculos.horaDe(it.habito) != null }.sortedBy { Calculos.horaDe(it.habito) }
    val sinHora = dia.habitos.filter { Calculos.horaDe(it.habito) == null }
    val siguiente = if (esHoy) Calculos.siguiente(dia, ahora) else null
    val quedan = dia.total - dia.hechos
    LazyColumn(modifier.fillMaxHeight(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item("t") {
            Column(Modifier.padding(top = 27.dp)) {
                BasicText(if (grande) Textos.diaCorto(hoy) else "Tu día", style = titulo(if (grande) 72.sp else 40.sp))
                Spacer(Modifier.height(10.dp))
                BasicText(
                    if (!esHoy) "Así fue: ${dia.hechos} de ${dia.total} hechos."
                    else "Son las ${Textos.hora(ahora)}. " + when (quedan) { 0 -> "Ya está todo."; 1 -> "Te queda 1 cosa."; else -> "Te quedan $quedan cosas." },
                    style = texto(16.sp, Colores.Tinta2),
                )
            }
        }
        if (sinHora.isNotEmpty()) {
            item("sin") {
                Column {
                    Seccion("Cuando quieras", Modifier.padding(top = 10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        sinHora.forEach { hh ->
                            val v = Textos.valorCorto(hh)
                            Etiqueta(hh.habito.nombre + (v?.let { "  $it" } ?: ""), fondo = if (hh.hecho) Colores.EgeoHondo else Colores.Panel, icono = Iconos.deHabito(hh.habito.icono))
                        }
                    }
                }
            }
        }
        item("ph") { Seccion("Por horas", Modifier.padding(top = 10.dp)) }
        var ahoraPuesto = false
        conHora.forEachIndexed { i, hh ->
            val hora = Calculos.horaDe(hh.habito)!!
            if (esHoy && !ahoraPuesto && hora.isAfter(ahora)) {
                ahoraPuesto = true
                item("ahora") { RayaAhora(ahora) }
            }
            item("h-${hh.habito.id}") {
                Hora(hh, hora, hh == siguiente, Textos.hechoA(libro, hh.habito, hoy), i == conHora.lastIndex, forzarEncima = e.encima == "dia:${hh.habito.id}") {
                    e.tocar(hh.habito, cuanto = Calculos.paso(hh.habito))
                }
            }
        }
        if (esHoy && !ahoraPuesto) item("ahora") { RayaAhora(ahora) }
    }
}

@Composable
private fun RayaAhora(ahora: LocalTime) {
    Row(Modifier.fillMaxWidth().height(54.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(Textos.hora(ahora), Modifier.width(58.dp), style = cifras(15.sp))
        Box(Modifier.size(12.dp).clip(CircleShape).background(Colores.Egeo))
        Spacer(Modifier.width(16.dp))
        Box(Modifier.clip(CircleShape).background(Colores.Egeo).padding(horizontal = 14.dp, vertical = 6.dp)) { BasicText("Ahora", style = fuerte(14.sp, Colores.SobreEgeo)) }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f).height(2.dp).background(Colores.Egeo))
    }
}

/** Una hora de tu día: la hora, el punto en la línea y la tarjeta. La siguiente, en Egeo. */
@Composable
private fun Hora(hh: HoyHabito, hora: LocalTime, siguiente: Boolean, hechoA: String?, ultima: Boolean, forzarEncima: Boolean, alTocar: () -> Unit) {
    val h = hh.habito
    val (hover, si) = encima(forzarEncima)
    Row(Modifier.fillMaxWidth().height(if (siguiente) 104.dp else 76.dp).padding(bottom = 8.dp)) {
        BasicText(Textos.hora(hora), Modifier.width(58.dp).padding(top = 22.dp), style = cifras(15.sp, if (hh.hecho) Colores.Gris else Colores.Tinta))
        Box(Modifier.width(12.dp).fillMaxHeight()) {
            if (!ultima) Box(Modifier.align(Alignment.TopCenter).padding(top = 30.dp).width(2.dp).fillMaxHeight().background(Colores.Panel3))
            Box(Modifier.padding(top = 24.dp).size(12.dp).clip(CircleShape).background(if (hh.hecho || siguiente) Colores.Egeo else Colores.Apagado))
        }
        Spacer(Modifier.width(16.dp))
        Row(
            Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(22.dp))
                .background(if (siguiente) Colores.Egeo else if (si) Colores.Panel2 else Colores.Panel).then(hover).padding(start = 20.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val tinta = if (siguiente) Colores.SobreEgeo else Colores.Tinta
            Column(Modifier.weight(1f)) {
                BasicText(h.nombre, style = fuerte(16.sp, tinta), maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = when {
                    siguiente -> "Lo siguiente" + (h.motivo.takeIf { it.isNotBlank() }?.let { ". $it" } ?: "")
                    hechoA != null -> hechoA
                    else -> Textos.subtitulo(hh)
                }
                BasicText(sub, style = texto(13.sp, if (siguiente) Colores.SobreEgeo.copy(alpha = 0.7f) else Colores.Gris), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (siguiente && (h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO)) {
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Colores.EgeoMedio)) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(hh.progreso).clip(CircleShape).background(Colores.SobreEgeo))
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            when {
                siguiente && (h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO) ->
                    Box(Modifier.height(40.dp).clip(CircleShape).background(Colores.SobreEgeo).clicable(alPulsar = alTocar).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                        BasicText("+${Calculos.paso(h)}", style = cifras(15.sp, Colores.Egeo))
                    }
                h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO -> BasicText(Textos.valorCorto(hh) ?: "", style = cifras(17.sp, tinta))
                else -> BotonFila(hh, alTocar)
            }
        }
    }
}

/** LA SEMANA en una columna: los tres datos, la semana de cada hábito y tus mejores días. */
@Composable
private fun ColumnaSemana(e: Estado, modifier: Modifier) {
    val libro = e.libro
    val hoy = e.hoy()
    val lunes = Calculos.lunes(hoy)
    val r = remember(libro, hoy) { Calculos.resumen(libro, lunes, lunes.plusDays(6), hoy) }
    val dias = listOf("L", "M", "X", "J", "V", "S", "D")
    LazyColumn(modifier.fillMaxHeight(), contentPadding = PaddingValues(bottom = 30.dp)) {
        item("t") {
            Column(Modifier.padding(top = 27.dp)) {
                BasicText("Tu semana", style = titulo(40.sp))
                Spacer(Modifier.height(10.dp))
                BasicText(Textos.rangoSemana(lunes), style = texto(16.sp, Colores.Tinta2))
                Spacer(Modifier.height(22.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Dato("${r.porcentaje} %", "cumplido", Modifier.weight(1f), alto = 96.dp, tam = 32)
                    Dato("${r.hechos}", "esta semana", Modifier.weight(1f), extra = "/${r.tocaban}", alto = 96.dp, tam = 32)
                }
                Spacer(Modifier.height(10.dp))
            }
        }
        item("rejilla") {
            Column(Modifier.fillMaxWidth().panel(24.dp).padding(horizontal = 18.dp, vertical = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    Spacer(Modifier.weight(1f))
                    dias.forEachIndexed { i, d ->
                        Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
                            BasicText(d, style = fuerte(13.sp, if (lunes.plusDays(i.toLong()) == hoy) Colores.Tinta else Colores.Gris2))
                        }
                    }
                }
                libro.activos.forEach { h ->
                    val fila = Calculos.semanaDe(libro, h, lunes, hoy)
                    Row(Modifier.fillMaxWidth().height(32.dp), verticalAlignment = Alignment.CenterVertically) {
                        BasicText(h.nombre, Modifier.weight(1f).padding(end = 6.dp), style = fuerte(13.sp, Colores.Tinta2), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        fila.forEachIndexed { i, p ->
                            Box(Modifier.width(30.dp), contentAlignment = Alignment.Center) {
                                Box(
                                    Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(colorDe(p))
                                        .then(if (lunes.plusDays(i.toLong()) == hoy && p != null) Modifier.border(1.5.dp, Colores.Tinta.copy(alpha = 0.5f), RoundedCornerShape(7.dp)) else Modifier),
                                )
                            }
                        }
                    }
                }
            }
        }
        item("rachas") {
            val mejores = libro.activos.map { it to Rachas.actual(libro, it, hoy) }.filter { it.first.tipo != Habito.Tipo.DEJAR }.sortedByDescending { it.second }.take(3)
            Column(Modifier.padding(top = 10.dp).fillMaxWidth().panel(24.dp).padding(18.dp)) {
                BasicText("Tus rachas", style = titulo(20.sp))
                Spacer(Modifier.height(10.dp))
                mejores.forEach { (h, n) ->
                    Row(Modifier.fillMaxWidth().height(36.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icono(Iconos.deHabito(h.icono), Colores.Egeo, tam = 18.dp)
                        Spacer(Modifier.width(10.dp))
                        BasicText(h.nombre, Modifier.weight(1f), style = texto(14.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicText(Textos.dias(n), style = fuerte(14.sp, Colores.Tinta2))
                    }
                }
            }
        }
    }
}

/** TU DÍA como página propia (en ventanas que no son anchas, donde no cabe junto a Hoy). */
@Composable
fun PaginaDia(e: Estado) {
    val dia = remember(e.libro, e.fecha) { Progreso.dia(e.libro, e.fecha) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        ColumnaDia(e, dia, Modifier.width(COLUMNA + 140.dp), grande = true)
    }
}
