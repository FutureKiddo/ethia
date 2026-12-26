package com.nocheconfy.kosmia.ui.pantallas

import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Frecuencia
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.HoyHabito
import com.nocheconfy.kosmia.logica.Libro
import com.nocheconfy.kosmia.logica.Progreso
import com.nocheconfy.kosmia.logica.Rachas
import com.nocheconfy.kosmia.ui.Ambiente
import com.nocheconfy.kosmia.ui.Calculos
import com.nocheconfy.kosmia.ui.HojaAbierta
import com.nocheconfy.kosmia.ui.Ruta
import com.nocheconfy.kosmia.ui.Textos
import com.nocheconfy.kosmia.ui.compartido
import com.nocheconfy.kosmia.ui.piezas.Barra
import com.nocheconfy.kosmia.ui.piezas.Pildora
import com.nocheconfy.kosmia.ui.piezas.PildoraOscura
import com.nocheconfy.kosmia.ui.piezas.Seccion
import com.nocheconfy.kosmia.ui.piezas.TextoQueCambia
import com.nocheconfy.kosmia.ui.piezas.chispas
import com.nocheconfy.kosmia.ui.piezas.panel
import com.nocheconfy.kosmia.ui.tema.Cifra
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.Sonido
import com.nocheconfy.kosmia.ui.tema.cifras
import com.nocheconfy.kosmia.ui.tema.entrada
import com.nocheconfy.kosmia.ui.tema.fuerte
import com.nocheconfy.kosmia.ui.tema.pulsable
import com.nocheconfy.kosmia.ui.tema.texto
import com.nocheconfy.kosmia.ui.tema.titulo
import java.time.LocalDate

/** Un hábito visto un día concreto (también los que ese día no tocan). */
data class Visto(val hh: HoyHabito, val toca: Boolean)

fun verDia(libro: Libro, fecha: LocalDate): List<Visto> = libro.activos.map { h ->
    val v = libro.valor(h.id, fecha)
    Visto(HoyHabito(h, v, h.progreso(v), h.cumple(v), Progreso.periodo(libro, h, fecha), Rachas.actual(libro, h, fecha)), h.toca(fecha))
}

/**
 * TUS HÁBITOS: todos, como mosaico. Arriba, la semana: toca otro día para ver (y corregir) cómo fue.
 * Cada tarjeta crece hasta su página al tocarla. Los hechos van en Egeo.
 */
@Composable
fun PantallaHabitos(amb: Ambiente) {
    val acc = amb.acc
    val nav = amb.nav
    val libro by acc.libro.collectAsState()
    val hoy = acc.hoy()
    var fechaTexto by rememberSaveable { mutableStateOf(hoy.toString()) }
    val fecha = LocalDate.parse(fechaTexto)
    val vistos = remember(libro, fecha) { verDia(libro, fecha) }
    val dia = remember(libro, fecha) { Progreso.dia(libro, fecha) }
    val archivados = remember(libro) { libro.habitos.filter { it.archivado && !it.borrado } }
    var verArchivados by rememberSaveable { mutableStateOf(false) }
    val recien = recienAbierta()

    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            GridCells.Fixed(2),
            Modifier.fillMaxSize(),
            contentPadding = rellenoPagina(abajo = 110.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item("cabecera", span = { GridItemSpan(maxLineSpan) }) { Cabecera(amb, Modifier.entrada(0, recien)) }
            item("titulo", span = { GridItemSpan(maxLineSpan) }) {
                Column(Modifier.entrada(1, recien)) {
                    TextoQueCambia(if (fecha == hoy) Textos.diaCorto(fecha) else Textos.diaCorto(fecha) + " · otro día", texto(15.sp, Colores.Gris))
                    Row(verticalAlignment = Alignment.Bottom) {
                        BasicText("Tus hábitos", Modifier.weight(1f).semantics { heading() }, style = titulo(44.sp))
                        Cifra("${dia.hechos}/${dia.total}", cifras(26.sp), Modifier.padding(bottom = 4.dp))
                    }
                }
            }
            item("semana", span = { GridItemSpan(maxLineSpan) }) {
                TiraSemana(libro, hoy, fecha, Modifier.padding(top = 4.dp, bottom = 4.dp).entrada(2, recien)) { fechaTexto = it.toString() }
            }
            if (vistos.isEmpty()) {
                item("vacio", span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.fillMaxWidth().panel().padding(20.dp).entrada(3, recien)) {
                        BasicText("Aún no tienes hábitos", style = fuerte(18.sp))
                        Spacer(Modifier.height(6.dp))
                        BasicText("Crea el primero con el botón de abajo. Escríbelo como lo dirías.", style = texto(14.sp, Colores.Gris))
                    }
                }
            }
            items(vistos, key = { it.hh.habito.id }) { v ->
                val i = vistos.indexOf(v)
                Tarjeta(
                    amb, v, fecha,
                    Modifier.animateItem(fadeInSpec = Muelles.efecto(), placementSpec = Muelles.espacial(IntOffset.VisibilityThreshold), fadeOutSpec = Muelles.efectoRapido()).entrada(3 + i, recien),
                )
            }
            if (archivados.isNotEmpty()) {
                item("archivados", span = { GridItemSpan(maxLineSpan) }) {
                    Column(Modifier.padding(top = 10.dp)) {
                        Row(
                            Modifier.fillMaxWidth().pulsable(Sonido.Tic, Haptica.Tic, escala = 0.98f) { verArchivados = !verArchivados },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Seccion("Archivados (${archivados.size})", Modifier.weight(1f))
                            val giro by animateFloatAsState(if (verArchivados) 90f else 0f, Muelles.espacial(), label = "flecha")
                            Icono(Iconos.derecha, Colores.Gris, Modifier.graphicsLayer { rotationZ = giro }, tam = 20.dp)
                        }
                        AnimatedVisibility(verArchivados, enter = expandVertically(Muelles.espacial()) + fadeIn(), exit = shrinkVertically(Muelles.efecto()) + fadeOut()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                archivados.forEach { h ->
                                    Row(Modifier.fillMaxWidth().panel(radio = 20.dp).padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icono(Iconos.deHabito(h.icono), Colores.Gris, tam = 20.dp)
                                        Spacer(Modifier.width(12.dp))
                                        BasicText(h.nombre, Modifier.weight(1f), style = fuerte(15.sp, Colores.Tinta2), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        PildoraOscura("Recuperar", alto = 40.dp, sonido = Sonido.Crear) {
                                            acc.archivar(h, false)
                                            nav.avisar("${h.nombre} vuelve a tu lista")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        Pildora(
            "Nuevo hábito",
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .fillMaxWidth()
                .entrada(4, recien),
            icono = Iconos.mas, alto = 60.dp, sonido = Sonido.Abrir,
        ) { nav.hoja = HojaAbierta.Nuevo() }
    }
}

/** L M X J V S D: la píldora de Egeo se desliza al día elegido; un puntito por cada día cerrado. */
@Composable
private fun TiraSemana(libro: Libro, hoy: LocalDate, fecha: LocalDate, modifier: Modifier = Modifier, alElegir: (LocalDate) -> Unit) {
    val lunes = Calculos.lunes(hoy)
    val dias = (0..6).map { lunes.plusDays(it.toLong()) }
    val anillos = remember(libro, lunes) { dias.map { d -> if (d.isAfter(hoy)) -1f else Progreso.dia(libro, d).let { if (it.total == 0) 0f else it.anillo } } }
    BoxWithConstraints(modifier.fillMaxWidth().height(60.dp)) {
        val hueco = 6.dp
        val ancho = (maxWidth - hueco * 6) / 7
        val elegido = dias.indexOf(fecha).coerceAtLeast(0)
        val x by animateDpAsState((ancho + hueco) * elegido, Muelles.espacial(), label = "dia")
        Box(Modifier.offset(x = x).width(ancho).fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(Colores.Egeo))
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(hueco)) {
            dias.forEachIndexed { i, d ->
                val futuro = d.isAfter(hoy)
                val es = i == elegido
                val tinta by animateColorAsState(if (es) Colores.SobreEgeo else if (futuro) Colores.Apagado else Colores.Tinta, Muelles.efecto(), label = "t")
                Column(
                    Modifier
                        .width(ancho)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (es) androidx.compose.ui.graphics.Color.Transparent else Colores.Panel)
                        .pulsable(Sonido.Tic, Haptica.Tic, escala = 0.92f, habilitado = !futuro, etiqueta = Textos.diaCorto(d)) { alElegir(d) }
                        .semantics { selected = es; contentDescription = Textos.diaCorto(d) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    BasicText(Frecuencia.INICIALES[i], style = fuerte(13.sp, tinta))
                    Spacer(Modifier.height(4.dp))
                    if (es) BasicText(d.dayOfMonth.toString(), style = fuerte(15.sp, tinta))
                    else Box(Modifier.size(6.dp).clip(CircleShape).background(when {
                        anillos[i] >= 0.999f -> Colores.Egeo
                        anillos[i] > 0f -> Colores.EgeoMedio
                        else -> Colores.Panel3
                    }))
                }
            }
        }
    }
}

/** Una tarjeta del mosaico. Arriba a la derecha, el valor (o el visto, que se toca para marcar). */
@Composable
private fun Tarjeta(amb: Ambiente, v: Visto, fecha: LocalDate, modifier: Modifier = Modifier) {
    val hh = v.hh
    val h = hh.habito
    val hecho = hh.hecho && v.toca && h.tipo != Habito.Tipo.DEJAR
    val fondo by animateColorAsState(if (hecho) Colores.Egeo else Colores.Panel, Muelles.efecto(), label = "fondo")
    val tinta by animateColorAsState(if (hecho) Colores.SobreEgeo else Colores.Tinta, Muelles.efecto(), label = "tinta")
    val gris = if (hecho) Colores.SobreEgeo.copy(alpha = 0.7f) else Colores.Gris
    var disparo by remember { mutableIntStateOf(0) }
    var primera by remember { mutableStateOf(true) }
    LaunchedEffect(hecho) { if (!primera && hecho) disparo++; primera = false }
    Column(
        modifier
            .height(158.dp)
            .compartido("tarjeta-${h.id}")
            .pulsable(Sonido.Abrir, Haptica.Toque, escala = 0.96f, etiqueta = "Abrir ${h.nombre}") { amb.nav.ir(Ruta.Detalle(h.id)) }
            .graphicsLayer { alpha = if (v.toca) 1f else 0.55f }
            .clip(RoundedCornerShape(26.dp))
            .background(fondo)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icono(Iconos.deHabito(h.icono), tinta, tam = 24.dp)
            Spacer(Modifier.weight(1f))
            // la esquina: se toca para marcar (si ese día toca)
            Box(
                Modifier
                    .chispas(disparo, Colores.SobreEgeo)
                    .clip(CircleShape)
                    .pulsable(
                        if (h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO) Sonido.Tic else null,
                        if (h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO) Haptica.Tic else null,
                        escala = 0.85f, habilitado = v.toca,
                        etiqueta = when {
                            h.tipo == Habito.Tipo.DEJAR -> if (hh.valor > 0) "Quitar la caída" else "Hoy he caído"
                            hecho -> "Desmarcar"
                            h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO -> "Sumar"
                            else -> "Marcar"
                        },
                    ) {
                        when (h.tipo) {
                            Habito.Tipo.CANTIDAD, Habito.Tipo.TIEMPO -> if (hh.hecho) amb.hacer.vaciar(h, fecha) else amb.hacer.sumar(h, fecha, Calculos.paso(h))
                            else -> amb.hacer.alternar(h, fecha)
                        }
                    }
                    .padding(4.dp),
            ) {
                val valor = Textos.valorCorto(hh)
                when {
                    hecho -> Icono(Iconos.hecho, tinta, tam = 22.dp)
                    valor != null -> Cifra(valor, fuerte(18.sp, tinta))
                    v.toca -> Box(Modifier.size(22.dp).clip(CircleShape).background(Colores.Panel3))
                    else -> {}
                }
            }
        }
        Spacer(Modifier.weight(1f))
        BasicText(h.nombre, style = fuerte(17.sp, tinta), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(3.dp))
        val sub = when {
            !v.toca -> "Hoy no toca"
            h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO -> null
            hh.racha >= 2 && h.tipo != Habito.Tipo.DEJAR -> "${Textos.dias(hh.racha)} seguidos"
            else -> Textos.subtitulo(hh)
        }
        if (sub != null) TextoQueCambia(sub, texto(13.sp, gris))
        else Barra(hh.progreso, Modifier.padding(top = 6.dp), fondo = if (hecho) Colores.EgeoMedio else Colores.Panel3, color = if (hecho) Colores.SobreEgeo else Colores.Egeo, alto = 5.dp)
    }
}
