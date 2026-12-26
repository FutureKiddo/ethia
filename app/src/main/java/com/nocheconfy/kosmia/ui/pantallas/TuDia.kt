package com.nocheconfy.kosmia.ui.pantallas

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.HoyHabito
import com.nocheconfy.kosmia.logica.Progreso
import com.nocheconfy.kosmia.ui.Ambiente
import com.nocheconfy.kosmia.ui.Calculos
import com.nocheconfy.kosmia.ui.HojaAbierta
import com.nocheconfy.kosmia.ui.Ruta
import com.nocheconfy.kosmia.ui.Textos
import com.nocheconfy.kosmia.ui.piezas.Barra
import com.nocheconfy.kosmia.ui.piezas.BotonRedondo
import com.nocheconfy.kosmia.ui.piezas.Etiqueta
import com.nocheconfy.kosmia.ui.piezas.Marcador
import com.nocheconfy.kosmia.ui.piezas.MarcadorDejar
import com.nocheconfy.kosmia.ui.piezas.Seccion
import com.nocheconfy.kosmia.ui.piezas.TextoQueCambia
import com.nocheconfy.kosmia.ui.piezas.panel
import com.nocheconfy.kosmia.ui.piezas.repetible
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos
import com.nocheconfy.kosmia.ui.tema.LocalBucles
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.Sonido
import com.nocheconfy.kosmia.ui.tema.entrada
import com.nocheconfy.kosmia.ui.tema.fuerte
import com.nocheconfy.kosmia.ui.tema.pulsable
import com.nocheconfy.kosmia.ui.tema.texto
import com.nocheconfy.kosmia.ui.tema.titulo
import java.time.LocalTime

private sealed interface Tramo {
    data class Cosa(val hh: HoyHabito, val hora: LocalTime, val siguiente: Boolean) : Tramo
    data class Ahora(val hora: LocalTime) : Tramo
}

/**
 * TU DÍA: lo de hoy por horas, con la línea de «Ahora» (su punto late) metida donde toca. Lo
 * siguiente va en Egeo. Arriba, lo que se puede hacer cuando quieras; abajo, los comodines.
 */
@Composable
fun PantallaDia(amb: Ambiente) {
    val acc = amb.acc
    val nav = amb.nav
    val libro by acc.libro.collectAsState()
    val hoy = acc.hoy()
    val ahora = acc.ahora()
    val dia = remember(libro, hoy) { Progreso.dia(libro, hoy) }
    val libres = remember(dia) { dia.habitos.filter { Calculos.horaDe(it.habito) == null } }
    val siguiente = remember(dia) { Calculos.siguiente(dia, ahora)?.takeIf { Calculos.horaDe(it.habito) != null } }
    val tramos = remember(dia, ahora) {
        val conHora = dia.habitos.mapNotNull { hh -> Calculos.horaDe(hh.habito)?.let { hh to it } }.sortedBy { it.second }
        val lista = ArrayList<Tramo>()
        var puesto = false
        conHora.forEach { (hh, t) ->
            if (!puesto && t.isAfter(ahora)) { lista += Tramo.Ahora(ahora); puesto = true }
            lista += Tramo.Cosa(hh, t, hh.habito.id == siguiente?.habito?.id)
        }
        if (!puesto) lista += Tramo.Ahora(ahora)
        lista
    }
    val comodines = remember(libro, dia) { Calculos.comodinesHoy(libro, dia, hoy) }
    val recien = recienAbierta()
    val quedan = dia.total - dia.hechos

    LazyColumn(Modifier.fillMaxSize(), contentPadding = rellenoPagina(abajo = 40.dp)) {
        item("cabecera") {
            Cabecera(amb, Modifier.entrada(0, recien)) {
                BotonRedondo(Iconos.mas, "Nuevo hábito", fondo = Colores.Egeo, tinta = Colores.SobreEgeo, sonido = Sonido.Abrir) { nav.hoja = HojaAbierta.Nuevo() }
            }
        }
        item("titulo") {
            Column(Modifier.entrada(1, recien)) {
                BasicText(Textos.diaCorto(hoy), Modifier.semantics { heading() }, style = titulo(44.sp))
                Spacer(Modifier.height(6.dp))
                TextoQueCambia(
                    "Son las ${Textos.hora(ahora)}. " + when (quedan) { 0 -> "No te queda nada."; 1 -> "Te queda 1 cosa."; else -> "Te quedan $quedan cosas." },
                    texto(16.sp, Colores.Tinta2),
                )
            }
        }
        if (libres.isNotEmpty()) {
            item("libres-t") { Seccion("Cuando quieras", Modifier.entrada(2, recien)) }
            item("libres") {
                LazyRow(
                    Modifier.hastaElBorde().entrada(3, recien),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(libres, key = { it.habito.id }) { hh -> Ficha(amb, hh) }
                }
            }
        }
        item("horas-t") { Seccion("Por horas", Modifier.entrada(4, recien)) }
        if (tramos.size == 1) {
            item("sin-horas") {
                BasicText("Nada con hora hoy. Ponle un aviso a un hábito y saldrá aquí.", Modifier.padding(vertical = 8.dp).entrada(5, recien), style = texto(14.sp, Colores.Gris))
            }
        }
        tramos.forEachIndexed { i, t ->
            when (t) {
                is Tramo.Ahora -> item("ahora") { LineaAhora(t.hora, Modifier.animateItem().entrada(5 + i, recien)) }
                is Tramo.Cosa -> item(t.hh.habito.id) {
                    FilaHora(amb, t, primero = i == 0, ultimo = i == tramos.lastIndex, modifier = Modifier.animateItem().entrada(5 + i, recien))
                }
            }
        }
        item("comodines") {
            Row(
                Modifier.padding(top = 26.dp).fillMaxWidth().panel().padding(18.dp).entrada(6 + tramos.size, recien),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    BasicText(
                        when (comodines) { 0 -> "Sin comodines esta semana"; 1 -> "Un comodín libre esta semana"; else -> "$comodines comodines libres esta semana" },
                        style = fuerte(16.sp),
                    )
                    Spacer(Modifier.height(2.dp))
                    BasicText(if (comodines == 0) "Hoy cuenta todo para tus rachas" else "Saltar un día no rompe la racha", style = texto(13.sp, Colores.Gris))
                }
                Icono(Iconos.estrella, if (comodines > 0) Colores.Egeo else Colores.Apagado, tam = 24.dp)
            }
        }
    }
}

/** Una ficha de «cuando quieras»: toca para sumar (o marcar). */
@Composable
private fun Ficha(amb: Ambiente, hh: HoyHabito) {
    val h = hh.habito
    val fondo by animateColorAsState(if (hh.hecho) Colores.EgeoHondo else Colores.Panel, Muelles.efecto(), label = "ficha")
    val hoy = amb.acc.hoy()
    val toque: Modifier = when (h.tipo) {
        Habito.Tipo.CANTIDAD, Habito.Tipo.TIEMPO -> if (hh.hecho) Modifier.pulsable(null, null) { amb.nav.ir(Ruta.Detalle(h.id)) } else Modifier.repetible { amb.hacer.sumar(h, hoy, Calculos.paso(h)) }
        else -> Modifier.pulsable(null, null) { amb.hacer.alternar(h, hoy) }
    }
    Row(
        Modifier.height(52.dp).clip(CircleShape).then(toque).background(fondo).padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icono(Iconos.deHabito(h.icono), if (hh.hecho) Colores.Egeo else Colores.Tinta, tam = 18.dp)
        Spacer(Modifier.width(10.dp))
        BasicText(h.nombre, style = fuerte(15.sp), maxLines = 1)
        Textos.valorCorto(hh)?.let {
            Spacer(Modifier.width(14.dp))
            TextoQueCambia(it, texto(14.sp, if (hh.hecho) Colores.Egeo else Colores.Gris))
        }
    }
}

/** El hueco de la hora crece con la letra del sistema: con letra grande «16:40» no se parte en dos líneas. */
@Composable
private fun anchoHora() = 50.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)

/** Una fila de la línea del tiempo: hora, el punto en la vía y la tarjeta. */
@Composable
private fun FilaHora(amb: Ambiente, t: Tramo.Cosa, primero: Boolean, ultimo: Boolean, modifier: Modifier = Modifier) {
    val hh = t.hh
    val h = hh.habito
    val hoy = amb.acc.hoy()
    val libro = amb.acc.libro.value
    val punto by animateColorAsState(if (hh.hecho) Colores.Egeo else if (t.siguiente) Colores.Egeo else Colores.Apagado, Muelles.efecto(), label = "punto")
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        BasicText(Textos.hora(t.hora), Modifier.width(anchoHora()).padding(top = 22.dp), style = texto(13.sp, if (t.siguiente) Colores.Tinta else Colores.Gris), maxLines = 1, softWrap = false)
        // la vía
        Box(Modifier.width(22.dp).fillMaxHeight()) {
            Canvas(Modifier.fillMaxSize()) {
                val x = size.width / 2
                val y = 30.dp.toPx()
                if (!primero) drawLine(Colores.Panel3, Offset(x, 0f), Offset(x, y), strokeWidth = 2.dp.toPx())
                if (!ultimo) drawLine(Colores.Panel3, Offset(x, y), Offset(x, size.height), strokeWidth = 2.dp.toPx())
                drawCircle(punto, radius = 4.5.dp.toPx(), center = Offset(x, y))
            }
        }
        Spacer(Modifier.width(8.dp))
        val fondo by animateColorAsState(if (t.siguiente) Colores.Egeo else Colores.Panel, Muelles.efecto(), label = "tarjeta")
        val tinta = if (t.siguiente) Colores.SobreEgeo else Colores.Tinta
        val gris = if (t.siguiente) Colores.SobreEgeo.copy(alpha = 0.72f) else Colores.Gris
        Column(
            Modifier
                .weight(1f)
                .padding(vertical = 4.dp)
                .pulsable(Sonido.Abrir, Haptica.Toque, escala = 0.98f, etiqueta = "Abrir ${h.nombre}") { amb.nav.ir(Ruta.Detalle(h.id)) }
                .panel(fondo, 20.dp)
                .padding(horizontal = 16.dp, vertical = 13.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BasicText(h.nombre, style = fuerte(16.sp, if (hh.hecho && !t.siguiente) Colores.Tinta2 else tinta), maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(2.dp))
                    val sub = when {
                        t.siguiente -> "Lo siguiente." + if (h.motivo.isNotBlank()) " ${h.motivo}" else ""
                        hh.hecho -> Textos.hechoA(libro, h, hoy)?.let { if (h.motivo.isNotBlank()) "Hecho, ${h.motivo.replaceFirstChar { c -> c.lowercase() }}" else it } ?: Textos.subtitulo(hh)
                        else -> Textos.subtitulo(hh)
                    }
                    TextoQueCambia(sub, texto(13.sp, gris), lineas = 2)
                }
                Spacer(Modifier.width(10.dp))
                when {
                    h.tipo == Habito.Tipo.DEJAR -> MarcadorDejar(hh.valor > 0, hh.racha) { amb.hacer.alternar(h, hoy) }
                    h.tipo == Habito.Tipo.SI_NO -> Marcador(hh.hecho, { amb.hacer.alternar(h, hoy) }, h.nombre, tam = 34.dp)
                    else -> Textos.valorCorto(hh)?.let { v ->
                        Box(Modifier.clip(CircleShape).repetible { amb.hacer.sumar(h, hoy, Calculos.paso(h)) }.padding(6.dp)) {
                            TextoQueCambia(if (h.tipo == Habito.Tipo.TIEMPO) "${hh.valor}/${h.meta}" else v, fuerte(15.sp, tinta))
                        }
                    }
                }
            }
            if (t.siguiente && (h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO)) {
                Spacer(Modifier.height(10.dp))
                Barra(hh.progreso, fondo = Colores.EgeoMedio, color = Colores.SobreEgeo, alto = 5.dp)
            }
        }
    }
}

/** La línea de «Ahora»: la hora, la etiqueta y un punto que late (si las animaciones continuas están permitidas). */
@Composable
private fun LineaAhora(hora: LocalTime, modifier: Modifier = Modifier) {
    val bucles = LocalBucles.current
    val latido = if (bucles) {
        rememberInfiniteTransition(label = "ahora").animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart), label = "l").value
    } else 0f
    Row(modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        BasicText(Textos.hora(hora), Modifier.width(anchoHora()), style = fuerte(14.sp), maxLines = 1, softWrap = false)
        Box(Modifier.width(22.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(9.dp).graphicsLayer { val e = 1f + latido * 1.6f; scaleX = e; scaleY = e; alpha = (1f - latido) * 0.55f }.clip(CircleShape).background(Colores.Egeo))
            Box(Modifier.size(9.dp).clip(CircleShape).background(Colores.Egeo))
        }
        Spacer(Modifier.width(8.dp))
        Etiqueta("Ahora", fondo = Colores.Egeo, tinta = Colores.SobreEgeo)
        Spacer(Modifier.width(8.dp))
        Box(Modifier.weight(1f).height(2.dp).background(Colores.Egeo))
    }
}
