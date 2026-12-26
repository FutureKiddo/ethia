package com.nocheconfy.kosmia.pc

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Dia
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.HoyHabito
import com.nocheconfy.kosmia.logica.Progreso
import com.nocheconfy.kosmia.logica.Rachas
import com.nocheconfy.kosmia.ui.Calculos
import com.nocheconfy.kosmia.ui.Textos
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos

/**
 * UNA A UNA en el PC: la carta grande en el centro, con sus botones y sus teclas (Espacio, +, L, C), y a la derecha
 * la fila de lo que queda. Sin ratón: se hace todo el día con el teclado.
 */
@Composable
fun PaginaUnaAUna(e: Estado, anchura: Anchura) {
    val libro = e.libro
    val hoy = e.hoy()
    val dia = remember(libro, hoy) { Progreso.dia(libro, hoy) }
    val fila = filaDeHoy(e, dia)
    val primero = fila.firstOrNull()
    Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(30.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            if (primero == null) Column(Modifier.padding(top = 120.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Anillo(1f, tam = 180.dp)
                Spacer(Modifier.height(24.dp))
                BasicText("Día cerrado", style = titulo(48.sp))
                BasicText("Mañana más.", style = texto(17.sp, Colores.Gris))
            } else Column(Modifier.widthIn(max = 700.dp).fillMaxHeight()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BasicText("Quedan ${fila.size} para hoy · lo siguiente", Modifier.weight(1f), style = texto(17.sp, Colores.Gris))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        repeat(dia.total) { i -> Box(Modifier.width(if (i < dia.hechos) 34.dp else 20.dp).height(7.dp).clip(CircleShape).background(if (i < dia.hechos) Colores.Egeo else Colores.Apagado)) }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Carta(e, primero, Modifier.weight(1f))
                Spacer(Modifier.height(18.dp))
                val h = primero.habito
                val conPaso = h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Boton("Hecho", Modifier.weight(1.3f), icono = Iconos.hecho, principal = true, tecla = "Espacio", alto = 60.dp) { e.alternar(h) }
                    // (las teclas de estos tres están a la derecha, en «Con el teclado»: dentro no caben)
                    if (conPaso) Boton("+${Calculos.paso(h)}${if (h.tipo == Habito.Tipo.TIEMPO) " min" else ""}", Modifier.weight(1f), alto = 60.dp) { e.tocar(h, cuanto = Calculos.paso(h)) }
                    Boton("En 30 min", Modifier.weight(1f), icono = Iconos.reloj, alto = 60.dp) { e.dejarParaLuego(h); e.saltar(h) }
                    val libres = Calculos.comodinesLibres(libro, h, hoy)
                    Boton(if (libres > 0) "Usar comodín" else "Sin comodín", Modifier.weight(1f), icono = Iconos.estrella, tinta = if (libres > 0) null else Colores.Gris2, alto = 60.dp) {
                        if (libres > 0) e.comodin(h) else { Sonidos.oir("error"); e.avisar("No te quedan comodines esta semana") }
                    }
                }
            }
        }
        if (anchura == Anchura.ANCHA && fila.isNotEmpty()) Cola(fila, primero, Modifier.width(360.dp))
    }
}

/**
 * La fila de «Una a una»: primero lo que toca ahora (Calculos.siguiente) y luego lo que queda; lo saltado con → (o
 * dejado para luego) se va al final. La usan la página y los atajos, así Espacio marca siempre la carta que se ve.
 */
fun filaDeHoy(e: Estado, dia: Dia = Progreso.dia(e.libro, e.hoy())): List<HoyHabito> {
    val siguiente = Calculos.siguiente(dia, e.ahora())
    val fila = listOfNotNull(siguiente) + dia.pendientes.filter { it != siguiente }
    // los comodines de hoy no vuelven a salir
    return fila.filter { e.libro.registro(it.habito.id, e.hoy())?.nota != "Comodín" }.sortedBy { e.saltados[it.habito.id] ?: 0 }
}

/** La carta del hábito: su nombre en grande, su porqué, lo que llevas y sus números. */
@Composable
private fun Carta(e: Estado, hh: HoyHabito, modifier: Modifier) {
    val libro = e.libro
    val hoy = e.hoy()
    val h = hh.habito
    val racha = remember(libro, h) { Rachas.actual(libro, h, hoy) }
    val mejor = remember(libro, h) { Rachas.mejor(libro, h, hoy) }
    val mes = remember(libro, h) { Calculos.mes(libro, h, hoy) }
    Box(modifier.fillMaxWidth()) {
        // las dos de detrás asoman por abajo (como un mazo)
        Box(Modifier.fillMaxSize().padding(horizontal = 44.dp).offset(y = 20.dp).panel(36.dp, Colores.Hondo))
        Box(Modifier.fillMaxSize().padding(horizontal = 22.dp).offset(y = 10.dp).panel(36.dp, Colores.Panel.copy(alpha = 0.7f).compositeOver(Colores.Fondo)))
        Column(Modifier.fillMaxSize().panel(36.dp).padding(34.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconoHabito(h.icono, false, 76.dp, Colores.Panel2)
                Spacer(Modifier.weight(1f))
                Etiqueta(Textos.cuando(h), fondo = Colores.Panel2, tinta = Colores.Tinta)
            }
            Spacer(Modifier.weight(1f))
            BasicText(h.nombre, style = titulo(80.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (h.motivo.isNotBlank()) {
                Spacer(Modifier.height(14.dp))
                BasicText(h.motivo, style = texto(19.sp, Colores.Tinta2))
            }
            if (h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO) {
                Spacer(Modifier.height(20.dp))
                BasicText(Textos.subtitulo(hh), style = fuerte(18.sp))
                Spacer(Modifier.height(12.dp))
                Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(Colores.Panel3)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(hh.progreso).clip(CircleShape).background(Colores.Egeo))
                }
            }
            Spacer(Modifier.weight(1f))
            Row(verticalAlignment = Alignment.Bottom) {
                Numero("$racha", "días seguidos", Modifier.weight(1f))
                Numero("$mejor", "tu mejor racha", Modifier.weight(1f))
                Numero("$mes %", "este mes", Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    (13 downTo 0).forEach { atras ->
                        val d = hoy.minusDays(atras.toLong())
                        val p = if (!h.toca(d)) -1f else h.progreso(libro.valor(h.id, d))
                        Box(Modifier.size(width = 13.dp, height = 30.dp).clip(RoundedCornerShape(5.dp)).background(colorDe(p)))
                    }
                }
            }
        }
    }
}

@Composable
private fun Numero(cifra: String, que: String, modifier: Modifier) {
    Column(modifier) {
        BasicText(cifra, style = cifras(48.sp))
        BasicText(que, style = texto(15.sp, Colores.Gris))
    }
}

/** Lo que queda hoy, en fila, y las teclas de esta página. */
@Composable
private fun Cola(fila: List<HoyHabito>, primero: HoyHabito?, modifier: Modifier) {
    Column(modifier.fillMaxHeight().padding(top = 40.dp)) {
        BasicText("Lo que queda", style = titulo(24.sp))
        Spacer(Modifier.height(14.dp))
        fila.forEachIndexed { i, hh ->
            val h = hh.habito
            Row(
                Modifier.fillMaxWidth().height(64.dp).padding(bottom = 6.dp).clip(RoundedCornerShape(18.dp))
                    .background(if (hh == primero) Colores.EgeoNoche else Colores.Panel).padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText("${i + 1}", Modifier.width(22.dp), style = cifras(14.sp, if (hh == primero) Colores.Egeo else Colores.Gris2))
                IconoHabito(h.icono, hh == primero, 34.dp, if (hh == primero) Colores.EgeoHondo else Colores.Panel2)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    BasicText(h.nombre, style = fuerte(15.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    BasicText(if (hh == primero) "Ahora" else Textos.cuando(h), style = texto(12.sp, if (hh == primero) Colores.Egeo else Colores.Gris), maxLines = 1)
                }
                Textos.valorCorto(hh)?.let { BasicText(it, style = cifras(14.sp, Colores.Tinta2)) }
            }
        }
        Spacer(Modifier.weight(1f))
        Column(Modifier.fillMaxWidth().panel(22.dp).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icono(IconosPc.teclado, Colores.Egeo, tam = 18.dp)
                Spacer(Modifier.width(10.dp))
                BasicText("Con el teclado", style = fuerte(15.sp))
            }
            AtajoLinea(listOf("Espacio"), "Hecho")
            AtajoLinea(listOf("+", "−"), "Sumar o quitar un paso")
            AtajoLinea(listOf("L"), "Luego (te avisa en 30 min)")
            AtajoLinea(listOf("C"), "Usar un comodín")
            AtajoLinea(listOf("→"), "Saltar al siguiente")
            AtajoLinea(listOf("Esc"), "Volver a Hoy")
        }
    }
}

@Composable
fun AtajoLinea(teclas: List<String>, que: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(96.dp)) { Teclas(*teclas.toTypedArray()) }
        BasicText(que, style = texto(14.sp, Colores.Tinta2))
    }
}
