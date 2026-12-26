package com.nocheconfy.kosmia.ui.pantallas

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Frecuencia
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.Libro
import com.nocheconfy.kosmia.logica.Rachas
import com.nocheconfy.kosmia.logica.TextoNatural
import com.nocheconfy.kosmia.ui.Ambiente
import com.nocheconfy.kosmia.ui.Calculos
import com.nocheconfy.kosmia.ui.HojaAbierta
import com.nocheconfy.kosmia.ui.Ruta
import com.nocheconfy.kosmia.ui.Textos
import com.nocheconfy.kosmia.ui.compartido
import com.nocheconfy.kosmia.ui.piezas.Barra
import com.nocheconfy.kosmia.ui.piezas.BotonRedondo
import com.nocheconfy.kosmia.ui.piezas.Etiqueta
import com.nocheconfy.kosmia.ui.piezas.IconoHabito
import com.nocheconfy.kosmia.ui.piezas.Paso
import com.nocheconfy.kosmia.ui.piezas.Pildora
import com.nocheconfy.kosmia.ui.piezas.PildoraOscura
import com.nocheconfy.kosmia.ui.piezas.Seccion
import com.nocheconfy.kosmia.ui.piezas.panel
import com.nocheconfy.kosmia.ui.tema.Cifra
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Contador
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.Iconos
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.Sonido
import com.nocheconfy.kosmia.ui.tema.cifras
import com.nocheconfy.kosmia.ui.tema.entrada
import com.nocheconfy.kosmia.ui.tema.fuerte
import com.nocheconfy.kosmia.ui.tema.pulsable
import com.nocheconfy.kosmia.ui.tema.texto
import com.nocheconfy.kosmia.ui.tema.titulo
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth

/**
 * La página de un hábito: la tarjeta crece desde el mosaico hasta aquí. Hoy, rachas, el mes en un
 * calendario (toca un día pasado para corregirlo), la nota de hoy, archivar y borrar.
 */
@Composable
fun PantallaDetalle(amb: Ambiente, id: String) {
    val acc = amb.acc
    val nav = amb.nav
    val libro by acc.libro.collectAsState()
    val hoy = acc.hoy()
    val h = libro.habito(id)
    if (h == null) {
        // borrado desde otro aparato: de vuelta (si al borrarlo desde aquí ya hemos vuelto, nada)
        LaunchedEffect(Unit) { if (nav.actual == Ruta.Detalle(id)) nav.volver() }
        return
    }
    val v = libro.valor(h.id, hoy)
    val hecho = h.cumple(v) && h.toca(hoy)
    val racha = remember(libro, id) { Rachas.actual(libro, h, hoy) }
    val mejor = remember(libro, id) { Rachas.mejor(libro, h, hoy) }
    val mes = remember(libro, id) { Calculos.mes(libro, h, hoy) }
    val recien = recienAbierta()
    val heroe by animateColorAsState(if (hecho && h.tipo != Habito.Tipo.DEJAR) Colores.Egeo else Colores.Panel, Muelles.efecto(), label = "heroe")
    val tinta = if (hecho && h.tipo != Habito.Tipo.DEJAR) Colores.SobreEgeo else Colores.Tinta
    val gris = if (hecho && h.tipo != Habito.Tipo.DEJAR) Colores.SobreEgeo.copy(alpha = 0.72f) else Colores.Gris

    LazyColumn(Modifier.fillMaxSize(), contentPadding = rellenoPagina(abajo = 40.dp)) {
        item("cabecera") {
            Cabecera(amb, Modifier.entrada(0, recien)) {
                BotonRedondo(Iconos.lapiz, "Editar", sonido = Sonido.Abrir) { nav.hoja = HojaAbierta.Editar(h.id) }
            }
        }
        item("heroe") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .compartido("tarjeta-${h.id}", RoundedCornerShape(30.dp))
                    .clip(RoundedCornerShape(30.dp))
                    .background(heroe)
                    .padding(22.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconoHabito(h.icono, hecho, tam = 56.dp, fondo = if (hecho && h.tipo != Habito.Tipo.DEJAR) Colores.EgeoMedio else Colores.Panel3)
                    Spacer(Modifier.weight(1f))
                    Etiqueta(Textos.cuando(h), fondo = if (hecho && h.tipo != Habito.Tipo.DEJAR) Colores.EgeoMedio else Colores.Panel3, tinta = tinta)
                }
                Spacer(Modifier.height(22.dp))
                BasicText(h.nombre, Modifier.semantics { heading() }, style = titulo(if (h.nombre.length > 22) 32.sp else 40.sp, tinta), maxLines = 3)
                Spacer(Modifier.height(6.dp))
                BasicText(TextoNatural.describir(h).ifBlank { h.frecuencia.texto }, style = texto(14.sp, gris))
                if (h.motivo.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    BasicText(h.motivo, style = texto(16.sp, tinta))
                }
                Spacer(Modifier.height(20.dp))
                ControlHoy(amb, h, v, hecho, tinta, gris)
            }
        }
        item("datos") {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp).entrada(2, recien), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DatoPanel(racha, if (h.tipo == Habito.Tipo.DEJAR) "días sin" else if (h.frecuencia.flexible) "seguidas" else "días seguidos", Modifier.weight(1f))
                DatoPanel(mejor, "tu mejor", Modifier.weight(1f))
                DatoPanel(mes, "últimos 30 días", Modifier.weight(1f), "%")
            }
        }
        item("mes") { Calendario(amb, libro, h, hoy, Modifier.padding(top = 10.dp).entrada(3, recien)) }
        item("nota") { Nota(amb, h, hoy, Modifier.entrada(4, recien)) }
        item("acciones") {
            Row(Modifier.fillMaxWidth().padding(top = 22.dp).entrada(5, recien), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PildoraOscura("Archivar", Modifier.weight(1f), icono = Iconos.archivar, sonido = Sonido.Cerrar) {
                    acc.archivar(h, true)
                    nav.volver()
                    nav.avisar("${h.nombre} archivado", "Deshacer") { acc.archivar(h, false) }
                }
                PildoraOscura("Borrar", Modifier.weight(1f), icono = Iconos.papelera, tinta = Colores.Aviso, sonido = Sonido.Error, haptica = Haptica.Rechazar) {
                    acc.borrar(h)
                    nav.volver()
                    nav.avisar("${h.nombre} borrado", "Deshacer") { acc.guardar(h.copy(borrado = false)) }
                }
            }
        }
    }
}

/** El control de hoy, según el tipo. */
@Composable
private fun ControlHoy(amb: Ambiente, h: Habito, v: Int, hecho: Boolean, tinta: Color, gris: Color) {
    val hoy = amb.acc.hoy()
    if (!h.toca(hoy)) {
        BasicText("Hoy no toca. ${h.frecuencia.texto}.", style = fuerte(15.sp, gris))
        return
    }
    when (h.tipo) {
        Habito.Tipo.SI_NO -> Pildora(
            if (hecho) "Hecho hoy" else "Marcar hoy",
            Modifier.fillMaxWidth(),
            icono = if (hecho) Iconos.hecho else null,
            fondo = if (hecho) Colores.SobreEgeo else Colores.Egeo,
            tinta = if (hecho) Colores.Egeo else Colores.SobreEgeo,
            sonido = null,
        ) { amb.hacer.alternar(h, hoy) }
        Habito.Tipo.DEJAR -> Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Contador(Rachas.actual(amb.acc.libro.value, h, hoy), cifras(38.sp, tinta), formato = { "$it" })
                BasicText(if (v > 0) "Hoy has caído" else "días sin", style = texto(13.sp, gris))
            }
            PildoraOscura(if (v > 0) "Quitar la caída" else "Hoy he caído", sonido = null) { amb.hacer.alternar(h, hoy) }
        }
        else -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                    Cifra("$v", cifras(38.sp, tinta), sube = true)
                    BasicText(" / ${h.meta} ${if (h.tipo == Habito.Tipo.TIEMPO) "min" else h.unidad}", Modifier.padding(bottom = 5.dp), style = fuerte(15.sp, gris))
                }
                Paso("", alMenos = { if (v > 0) amb.hacer.sumar(h, hoy, -Calculos.paso(h)) }, alMas = { amb.hacer.sumar(h, hoy, Calculos.paso(h)) })
            }
            Spacer(Modifier.height(12.dp))
            Barra(h.progreso(v), fondo = if (hecho) Colores.EgeoMedio else Colores.Panel3, color = if (hecho) Colores.SobreEgeo else Colores.Egeo)
        }
    }
}

@Composable
private fun DatoPanel(valor: Int, que: String, modifier: Modifier = Modifier, unidad: String = "") {
    Column(modifier.panel(radio = 22.dp).padding(16.dp)) {
        Contador(valor, cifras(30.sp), formato = { if (unidad.isEmpty()) "$it" else "$it $unidad" })
        Spacer(Modifier.height(2.dp))
        BasicText(que, style = texto(12.sp, Colores.Gris), maxLines = 1)
    }
}

/** El mes en un calendario. Las flechas cambian de mes (desliza hacia el lado que toca). */
@Composable
private fun Calendario(amb: Ambiente, libro: Libro, h: Habito, hoy: LocalDate, modifier: Modifier = Modifier) {
    var mesTexto by rememberSaveable { mutableStateOf(YearMonth.from(hoy).toString()) }
    val mes = YearMonth.parse(mesTexto)
    var adelante by remember { mutableStateOf(true) }
    Column(modifier.fillMaxWidth().panel().padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(mes, Modifier.weight(1f), label = "nombre mes", transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }) {
                BasicText(Textos.mes(it.atDay(1)), style = fuerte(17.sp))
            }
            BotonRedondo(Iconos.izquierda, "Mes anterior", tam = 38.dp, sonido = Sonido.Tic, haptica = Haptica.Tic) {
                adelante = false; mesTexto = mes.minusMonths(1).toString()
            }
            Spacer(Modifier.width(8.dp))
            BotonRedondo(Iconos.derecha, "Mes siguiente", tam = 38.dp, sonido = Sonido.Tic, haptica = Haptica.Tic) {
                if (mes.isBefore(YearMonth.from(hoy))) { adelante = true; mesTexto = mes.plusMonths(1).toString() }
            }
        }
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth()) {
            Frecuencia.INICIALES.forEach { BasicText(it, Modifier.weight(1f), style = texto(12.sp, Colores.Gris).copy(textAlign = TextAlign.Center)) }
        }
        Spacer(Modifier.height(8.dp))
        AnimatedContent(
            mes,
            transitionSpec = {
                val d = if (adelante) 1 else -1
                (slideInHorizontally(Muelles.pantalla) { it / 3 * d } + fadeIn(tween(200, 60))) togetherWith (slideOutHorizontally(Muelles.pantalla) { -it / 3 * d } + fadeOut(tween(120)))
            },
            label = "mes",
        ) { m ->
            val primero = m.atDay(1)
            val hueco = primero.dayOfWeek.value - 1
            val dias = m.lengthOfMonth()
            val filas = (hueco + dias + 6) / 7
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(filas) { f ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(7) { c ->
                            val n = f * 7 + c - hueco + 1
                            if (n < 1 || n > dias) Spacer(Modifier.weight(1f))
                            else {
                                val d = m.atDay(n)
                                Celda(amb, libro, h, d, hoy, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Celda(amb: Ambiente, libro: Libro, h: Habito, d: LocalDate, hoy: LocalDate, modifier: Modifier) {
    val futuro = d.isAfter(hoy)
    val toca = h.toca(d)
    val p = if (futuro || !toca) 0f else h.progreso(libro.valor(h.id, d))
    val fondo by animateColorAsState(
        when {
            futuro || !toca -> Color.Transparent
            p >= 0.999f -> Colores.Egeo
            p > 0f -> Colores.EgeoMedio
            d == hoy -> Colores.Panel2
            else -> Colores.Panel3
        }, Muelles.efecto(), label = "celda",
    )
    val tinta = when {
        p >= 0.999f -> Colores.SobreEgeo
        futuro || !toca -> Colores.Apagado
        else -> Colores.Tinta2
    }
    Box(
        modifier
            .aspectRatio(1f)
            .heightIn(max = 48.dp)
            .pulsable(null, null, escala = 0.85f, habilitado = toca && !futuro, etiqueta = Textos.diaCorto(d)) {
                when (h.tipo) {
                    Habito.Tipo.SI_NO, Habito.Tipo.DEJAR -> amb.hacer.alternar(h, d)
                    else -> if (h.cumple(libro.valor(h.id, d))) amb.hacer.vaciar(h, d) else amb.hacer.completar(h, d)
                }
            }
            .clip(CircleShape)
            .background(fondo)
            .let { if (d == hoy) it.border(2.dp, Colores.Egeo, CircleShape) else it }
            .semantics { contentDescription = "${Textos.diaCorto(d)}: " + if (!toca) "no toca" else if (p >= 0.999f) "hecho" else "sin hacer" },
        contentAlignment = Alignment.Center,
    ) { BasicText(d.dayOfMonth.toString(), style = fuerte(13.sp, tinta)) }
}

/** La nota de hoy: se guarda sola al dejar de escribir. */
@Composable
private fun Nota(amb: Ambiente, h: Habito, hoy: LocalDate, modifier: Modifier = Modifier) {
    val guardada = amb.acc.libro.value.registro(h.id, hoy)?.nota.orEmpty()
    var t by rememberSaveable(h.id) { mutableStateOf(guardada) }
    LaunchedEffect(t) {
        if (t == guardada) return@LaunchedEffect
        delay(700)
        amb.acc.nota(h, hoy, t)
    }
    Column(modifier) {
        Seccion("Nota de hoy")
        Box(Modifier.fillMaxWidth().heightIn(min = 88.dp).panel(radio = 22.dp).padding(18.dp)) {
            if (t.isEmpty()) BasicText("Cómo ha ido, qué ha costado…", style = texto(15.sp, Colores.Gris2))
            BasicTextField(
                t, { t = it.take(500) },
                Modifier.fillMaxWidth().semantics { contentDescription = "Nota de hoy" },
                textStyle = texto(15.sp),
                cursorBrush = SolidColor(Colores.Egeo),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            )
        }
    }
}
