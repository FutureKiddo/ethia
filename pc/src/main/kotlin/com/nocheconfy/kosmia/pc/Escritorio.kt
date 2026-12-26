package com.nocheconfy.kosmia.pc

import androidx.compose.foundation.border
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.Progreso
import com.nocheconfy.kosmia.ui.Calculos
import com.nocheconfy.kosmia.ui.Textos
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos

/** Lo ancho que es la ventana: con todo a la vista, con dos columnas, o con la barra en iconos. */
enum class Anchura { ANCHA, MEDIA, ESTRECHA }

/**
 * La ventana de Kosmia: la barra de la izquierda (nunca abajo) y la página. Cuanto más ancha la ventana, más se ve
 * a la vez: en Hoy, la lista, tu día por horas y la semana.
 */
@Composable
fun Escritorio(e: Estado) {
    BoxWithConstraints(Modifier.fillMaxSize().background(Colores.Fondo)) {
        val anchura = when {
            maxWidth >= 1360.dp -> Anchura.ANCHA
            maxWidth >= 1000.dp -> Anchura.MEDIA
            else -> Anchura.ESTRECHA
        }
        Row(Modifier.fillMaxSize().padding(14.dp)) {
            Barra(e, anchura)
            Spacer(Modifier.width(if (anchura == Anchura.ESTRECHA) 20.dp else 32.dp))
            Box(Modifier.weight(1f).fillMaxHeight().padding(top = 12.dp, end = 18.dp)) {
                when (e.pagina) {
                    Pagina.HOY -> PaginaHoy(e, anchura)
                    Pagina.DIA -> PaginaDia(e)
                    Pagina.UNA -> PaginaUnaAUna(e, anchura)
                    Pagina.HABITOS -> PaginaHabitos(e, anchura)
                    Pagina.SEMANA -> PaginaSemana(e, anchura)
                    Pagina.AJUSTES -> PaginaAjustes(e, anchura)
                }
            }
        }
        HojaAbierta(e)
        e.menu?.let { MenuHabito(e, it) }
        if (e.arrastrando) Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.78f)).padding(14.dp)
                .border(2.dp, Colores.Egeo, RoundedCornerShape(30.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                Modifier.clip(RoundedCornerShape(30.dp)).background(Colores.Panel).padding(horizontal = 56.dp, vertical = 44.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.size(84.dp).clip(CircleShape).background(Colores.EgeoNoche), contentAlignment = Alignment.Center) { Icono(Iconos.traer, Colores.Egeo, tam = 38.dp) }
                Spacer(Modifier.height(20.dp))
                BasicText("Suelta para traer tus hábitos", style = titulo(34.sp))
                Spacer(Modifier.height(8.dp))
                BasicText("Una copia de Kosmia o de Glaux: se juntan con los tuyos, sin borrar nada.", style = texto(16.sp, Colores.Gris))
            }
        }
        e.aviso?.let { a ->
            // se va solo a los 4 s (o a los 7 si tiene «Deshacer»)
            LaunchedEffect(a) { delay(if (a.accion != null) 7_000 else 4_000); if (e.aviso == a) e.aviso = null }
            Row(
                Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp).clip(CircleShape).background(Colores.Panel3)
                    .padding(start = 22.dp, end = if (a.accion != null) 8.dp else 22.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(a.texto, Modifier.padding(vertical = 5.dp), style = fuerte(15.sp))
                if (a.accion != null) {
                    Spacer(Modifier.width(14.dp))
                    Box(Modifier.clip(CircleShape).background(Colores.Egeo).clicable { e.aviso = null; a.alPulsar?.invoke() }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        BasicText(a.accion, style = fuerte(14.sp, Colores.SobreEgeo))
                    }
                }
            }
        }
    }
}

/** La barra de la izquierda: Kosmia, las páginas (con su dato vivo), lo siguiente que toca y tu casa. */
@Composable
private fun Barra(e: Estado, anchura: Anchura) {
    val estrecha = anchura == Anchura.ESTRECHA
    val libro = e.libro
    val hoy = e.hoy()
    val dia = Progreso.dia(libro, hoy)
    val resumen = Calculos.resumen(libro, Calculos.lunes(hoy), Calculos.lunes(hoy).plusDays(6), hoy)
    val quedan = dia.total - dia.hechos
    val paginas = Pagina.entries.filter { it != Pagina.AJUSTES && (it != Pagina.DIA || anchura != Anchura.ANCHA) }
    Column(
        Modifier.fillMaxHeight().width(if (estrecha) 76.dp else 276.dp).panel(28.dp).padding(if (estrecha) 12.dp else 14.dp),
        horizontalAlignment = if (estrecha) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Row(Modifier.padding(start = if (estrecha) 0.dp else 6.dp, top = 6.dp, bottom = 22.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(50.dp).clip(RoundedCornerShape(15.dp)).background(Colores.EgeoNoche), contentAlignment = Alignment.Center) {
                Icono(Iconos.meandro, Colores.Egeo, tam = 26.dp)
            }
            if (!estrecha) {
                Spacer(Modifier.width(14.dp))
                Column {
                    BasicText("Kosmia", style = titulo(27.sp))
                    Spacer(Modifier.height(3.dp))
                    BasicText(Textos.fechaLarga(hoy), style = texto(13.sp, Colores.Gris), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        paginas.forEach { p ->
            val dato = when (p) {
                Pagina.HOY -> "${dia.hechos}/${dia.total}"
                Pagina.DIA -> Calculos.siguiente(dia, e.ahora())?.let { s -> Calculos.horaDe(s.habito)?.let { Textos.hora(it) } }
                Pagina.UNA -> if (quedan == 0) null else "$quedan"
                Pagina.HABITOS -> "${libro.activos.size}"
                Pagina.SEMANA -> "${resumen.porcentaje} %"
                Pagina.AJUSTES -> null
            }
            ElementoBarra(p, e.pagina == p, estrecha, dato, e.encima == "barra:${p.name}") { e.pagina = p; e.menu = null }
            Spacer(Modifier.height(6.dp))
        }
        Spacer(Modifier.weight(1f))
        if (!estrecha) {
            Siguiente(e)
            Spacer(Modifier.height(12.dp))
        }
        FilaCasa(e, estrecha)
    }
}

@Composable
private fun ElementoBarra(p: Pagina, elegida: Boolean, estrecha: Boolean, dato: String?, forzado: Boolean, alPulsar: () -> Unit) {
    val (hover, si) = encima(forzado)
    val fondo by animateColorAsState(if (elegida) Colores.Egeo else if (si) Colores.Panel2 else Color.Transparent)
    val tinta = if (elegida) Colores.SobreEgeo else Colores.Tinta
    if (estrecha) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(fondo).then(hover).clicable(alPulsar = alPulsar), contentAlignment = Alignment.Center) {
            Icono(p.icono, if (elegida) tinta else Colores.Tinta2, tam = 22.dp, descripcion = p.nombre)
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().height(54.dp).clip(CircleShape).background(fondo).then(hover).clicable(alPulsar = alPulsar).padding(start = 20.dp, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icono(p.icono, if (elegida) tinta else Colores.Tinta2, tam = 22.dp)
        Spacer(Modifier.width(16.dp))
        BasicText(p.nombre, Modifier.weight(1f), style = fuerte(17.sp, tinta), maxLines = 1)
        when {
            si && !elegida -> Teclas("Ctrl", p.tecla)
            dato != null -> BasicText(dato, style = cifras(14.sp, if (elegida) Colores.SobreEgeo.copy(alpha = 0.65f) else Colores.Gris))
        }
    }
}

/** Lo siguiente que toca hoy, con su botón: se marca sin ir a ningún sitio. */
@Composable
private fun Siguiente(e: Estado) {
    val dia = Progreso.dia(e.libro, e.hoy())
    val s = Calculos.siguiente(dia, e.ahora()) ?: return
    val h = s.habito
    Row(Modifier.fillMaxWidth().panel(22.dp, Colores.Panel2).padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            BasicText(Calculos.horaDe(h)?.let { "Lo siguiente · " + Textos.hora(it) } ?: "Lo siguiente", style = texto(13.sp, Colores.Gris))
            BasicText(h.nombre, style = titulo(19.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            BasicText(Textos.subtitulo(s), style = texto(13.sp, Colores.Tinta2), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(46.dp).clip(CircleShape).background(Colores.Egeo).clicable { e.tocar(h, cuanto = Calculos.paso(h)) }, contentAlignment = Alignment.Center) {
            if (h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO) BasicText("+${Calculos.paso(h)}", style = cifras(15.sp, Colores.SobreEgeo))
            else Icono(Iconos.hecho, Colores.SobreEgeo, tam = 22.dp)
        }
    }
}

/** Tu casa (la sincronización) y los ajustes, abajo del todo. */
@Composable
private fun FilaCasa(e: Estado, estrecha: Boolean) {
    val c = e.casa
    val (hover, si) = encima(e.encima == "barra:AJUSTES")
    val elegida = e.pagina == Pagina.AJUSTES
    if (estrecha) {
        Box(Modifier.size(52.dp).clip(CircleShape).background(if (elegida) Colores.Egeo else if (si) Colores.Panel2 else Color.Transparent).then(hover).clicable { e.pagina = Pagina.AJUSTES }, contentAlignment = Alignment.Center) {
            Icono(Iconos.ajustes, if (elegida) Colores.SobreEgeo else Colores.Tinta2, tam = 22.dp, descripcion = "Ajustes")
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(if (elegida) Colores.Panel2 else if (si) Colores.Panel2 else Color.Transparent)
            .then(hover).clicable { e.pagina = Pagina.AJUSTES }.padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(if (c.conectada) Colores.EgeoNoche else Colores.Panel3), contentAlignment = Alignment.Center) {
            Icono(Iconos.casa, if (c.conectada) Colores.Egeo else Colores.Gris, tam = 20.dp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            BasicText(if (c.conectada) "En tu casa" else "Solo en este PC", style = fuerte(15.sp))
            BasicText(if (!c.conectada) "Únete desde Ajustes" else if (c.error != null) "Sin conexión ahora" else "Al día · ${c.hace}", style = texto(12.sp, Colores.Gris), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icono(Iconos.ajustes, if (elegida) Colores.Egeo else Colores.Tinta2, tam = 22.dp, descripcion = "Ajustes")
        Spacer(Modifier.width(6.dp))
    }
}

/** El menú del clic derecho de un hábito, donde se hizo el clic (sin salirse de la ventana). */
@Composable
private fun MenuHabito(e: Estado, m: Menu) {
    val h = e.habito(m.habito) ?: return
    val hecho = h.cumple(e.libro.valor(h.id, e.fecha))
    val dens = LocalDensity.current
    val opciones = buildList<Triple<ImageVector, String, String>?> {
        add(Triple(if (hecho) Iconos.deshacer else Iconos.hecho, if (hecho) "Deshacer lo de hoy" else "Hecho hoy", "Espacio"))
        if (h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO) add(Triple(Iconos.mas, "Sumar ${Calculos.paso(h)}", "+"))
        add(Triple(Iconos.luego, "Recordármelo en 30 min", "L"))
        add(Triple(Iconos.estrella, "Ver su ficha", "Intro"))
        add(Triple(Iconos.lapiz, "Cambiar", "F2"))
        add(null)
        add(Triple(if (h.archivado) Iconos.deshacer else Iconos.archivar, if (h.archivado) "Recuperar" else "Archivar", "Ctrl Supr"))
        add(Triple(Iconos.papelera, "Borrar", "Supr"))
    }
    BoxWithConstraints(Modifier.fillMaxSize().clicable { e.menu = null }) {
        // sin salirse de la ventana: si no cabe a la derecha o abajo del clic, se abre hacia el otro lado
        val alto = 44.dp + 42.dp * opciones.count { it != null } + 11.dp
        val x = with(dens) { m.donde.x.toDp() }.let { if (it + 300.dp > maxWidth - 8.dp) it - 300.dp else it }.coerceAtLeast(8.dp)
        val y = with(dens) { m.donde.y.toDp() }.let { if (it + alto > maxHeight - 8.dp) it - alto else it }.coerceAtLeast(8.dp)
        Column(
            Modifier.offset(x, y).widthIn(min = 290.dp).width(300.dp)
                .clip(RoundedCornerShape(18.dp)).background(Colores.Panel2).padding(6.dp),
        ) {
            Row(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Icono(Iconos.deHabito(h.icono), Colores.Egeo, tam = 16.dp)
                Spacer(Modifier.width(8.dp))
                BasicText(h.nombre, style = fuerte(13.sp, Colores.Gris), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            opciones.forEachIndexed { i, o ->
                if (o == null) { Box(Modifier.padding(vertical = 5.dp, horizontal = 10.dp).fillMaxWidth().height(1.dp).background(Colores.Panel3)); return@forEachIndexed }
                val (icono, nombre, tecla) = o
                val peligro = nombre == "Borrar"
                val (hover, si) = encima(i == 0 && e.encima == "menu")
                Row(
                    Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(12.dp)).background(if (si) Colores.Panel3 else Color.Transparent)
                        .then(hover).clicable { e.menu = null; accionDeMenu(e, h, nombre) }.padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icono(icono, if (peligro) Colores.Aviso else Colores.Tinta2, tam = 18.dp)
                    Spacer(Modifier.width(12.dp))
                    BasicText(nombre, Modifier.weight(1f), style = texto(14.sp, if (peligro) Colores.Aviso else Colores.Tinta))
                    Teclas(*tecla.split(' ').toTypedArray(), fondo = Colores.Panel, tinta = Colores.Gris2)
                }
            }
        }
    }
}

/** Lo que hace cada línea del menú del clic derecho (las mismas cosas que sus teclas). */
private fun accionDeMenu(e: Estado, h: Habito, nombre: String) {
    when {
        nombre == "Hecho hoy" || nombre == "Deshacer lo de hoy" -> e.alternar(h)
        nombre.startsWith("Sumar") -> e.tocar(h, cuanto = Calculos.paso(h))
        nombre.startsWith("Recordármelo") -> e.dejarParaLuego(h)
        nombre == "Ver su ficha" -> { e.elegido = h.id; e.pagina = Pagina.HABITOS }
        nombre == "Cambiar" -> e.hoja = Hoja.Editar(h.id)
        nombre == "Archivar" -> e.archivar(h)
        nombre == "Recuperar" -> e.archivar(h, false)
        nombre == "Borrar" -> e.hoja = Hoja.Borrar(h.id)
    }
}

/** Para las páginas: el ancho de una columna de lectura cómoda. */
val COLUMNA: Dp = 560.dp
