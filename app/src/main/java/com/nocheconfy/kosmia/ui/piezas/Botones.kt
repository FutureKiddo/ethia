package com.nocheconfy.kosmia.ui.piezas

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.Sonido
import com.nocheconfy.kosmia.ui.tema.fuerte
import com.nocheconfy.kosmia.ui.tema.pulsable

/** El botón principal: píldora llena de Egeo (en Elysium sería blanco mármol). */
@Composable
fun Pildora(
    texto: String,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    fondo: Color = Colores.Egeo,
    tinta: Color = Colores.SobreEgeo,
    alto: Dp = 56.dp,
    habilitado: Boolean = true,
    sonido: Sonido? = Sonido.Toque,
    haptica: Haptica? = Haptica.Toque,
    relleno: Dp = RELLENO_PILDORA,
    alPulsar: () -> Unit,
) {
    val f by animateColorAsState(if (habilitado) fondo else Colores.Panel3, Muelles.efecto(), label = "fondo")
    val t by animateColorAsState(if (habilitado) tinta else Colores.Gris2, Muelles.efecto(), label = "tinta")
    Row(
        modifier
            .height(alto)
            .pulsable(sonido, haptica, habilitado = habilitado, alPulsar = alPulsar)
            .clip(CircleShape)
            .background(f)
            .padding(horizontal = relleno),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icono != null) {
            Icono(icono, t, tam = 20.dp)
            Spacer(Modifier.width(8.dp))
        }
        BasicText(texto, style = fuerte(16.sp, t), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** El botón de al lado: píldora gris oscura. */
@Composable
fun PildoraOscura(
    texto: String,
    modifier: Modifier = Modifier,
    icono: ImageVector? = null,
    alto: Dp = 52.dp,
    tinta: Color = Colores.Tinta,
    habilitado: Boolean = true,
    sonido: Sonido? = Sonido.Toque,
    haptica: Haptica? = Haptica.Toque,
    relleno: Dp = RELLENO_PILDORA,
    alPulsar: () -> Unit,
) = Pildora(texto, modifier, icono, Colores.Panel2, tinta, alto, habilitado, sonido, haptica, relleno, alPulsar)

/** El aire a los lados del texto de una píldora. */
val RELLENO_PILDORA = 22.dp

/**
 * Lo que mide una píldora con [texto] entero (con la letra que haya puesta), para decidir si dos caben
 * una al lado de la otra sin cortarse: en el A57 (384 dp) «Sin comodín» salía «Sin como…».
 */
@Composable
fun anchoPildora(texto: String, conIcono: Boolean, relleno: Dp = RELLENO_PILDORA): Dp {
    val medidor = rememberTextMeasurer()
    val densidad = LocalDensity.current
    val px = remember(texto, densidad) { medidor.measure(texto, fuerte(16.sp, Colores.Tinta), maxLines = 1).size.width }
    // +2 dp por el redondeo de los píxeles
    return with(densidad) { px.toDp() } + relleno * 2 + (if (conIcono) 28.dp else 0.dp) + 2.dp
}

/** Botón redondo de 44 dp con un icono (atrás, ajustes, añadir…). */
@Composable
fun BotonRedondo(
    icono: ImageVector,
    descripcion: String,
    modifier: Modifier = Modifier,
    fondo: Color = Colores.Panel2,
    tinta: Color = Colores.Tinta,
    tam: Dp = 44.dp,
    sonido: Sonido? = Sonido.Toque,
    haptica: Haptica? = Haptica.Toque,
    alPulsar: () -> Unit,
) {
    Box(
        modifier
            .size(tam)
            .pulsable(sonido, haptica, escala = 0.9f, etiqueta = descripcion, alPulsar = alPulsar)
            .semantics { contentDescription = descripcion }
            .clip(CircleShape)
            .background(fondo),
        contentAlignment = Alignment.Center,
    ) { Icono(icono, tinta, tam = tam * 0.46f) }
}

/** Una etiqueta pequeña (las piezas que Kosmia entiende al escribir, «Noche · 22:00»…). */
@Composable
fun Etiqueta(texto: String, modifier: Modifier = Modifier, fondo: Color = Colores.Panel2, tinta: Color = Colores.Tinta) {
    BasicText(
        texto,
        modifier.clip(CircleShape).background(fondo).padding(horizontal = 12.dp, vertical = 7.dp),
        style = fuerte(13.sp, tinta),
        maxLines = 1,
    )
}

/**
 * Interruptor propio: la bolita viaja con un muelle que rebota y se estira un poco mientras viaja
 * (como una gota). Suena «tic» y vibra al cruzar.
 */
@Composable
fun Interruptor(activo: Boolean, descripcion: String, modifier: Modifier = Modifier, alCambiar: (Boolean) -> Unit) {
    val x by animateDpAsState(if (activo) 22.dp else 0.dp, Muelles.espacialRapido(), label = "bolita")
    val fondo by animateColorAsState(if (activo) Colores.Egeo else Colores.Panel3, Muelles.efecto(), label = "fondo")
    val bolita by animateColorAsState(if (activo) Colores.SobreEgeo else Colores.Gris, Muelles.efecto(), label = "bolita")
    // se estira mientras viaja: cuanto más lejos del destino, más ancha
    val destino = if (activo) 22f else 0f
    val estira by animateFloatAsState(1f + (kotlin.math.abs(x.value - destino) / 22f).coerceAtMost(1f) * 0.35f, Muelles.efectoRapido(), label = "estira")
    Box(
        modifier
            .size(54.dp, 32.dp)
            .pulsable(Sonido.Tic, Haptica.Umbral, escala = 0.94f, etiqueta = descripcion, rol = Role.Switch) { alCambiar(!activo) }
            .semantics { contentDescription = descripcion; stateDescription = if (activo) "Activado" else "Desactivado" }
            .clip(CircleShape)
            .background(fondo)
            .padding(4.dp),
    ) {
        Box(
            Modifier
                .offset(x = x)
                .size(24.dp)
                .graphicsLayer { scaleX = estira; scaleY = 1f / estira }
                .clip(CircleShape)
                .background(bolita)
        )
    }
}

/**
 * Selector de opciones (Semana | Mes…): la píldora de Egeo se desliza con muelle hasta la elegida.
 */
@Composable
fun Segmentado(opciones: List<String>, elegida: Int, modifier: Modifier = Modifier, alto: Dp = 40.dp, alElegir: (Int) -> Unit) {
    BoxWithConstraints(modifier.height(alto).clip(CircleShape).background(Colores.Panel2).padding(4.dp)) {
        val ancho = maxWidth / opciones.size
        val x by animateDpAsState(ancho * elegida, Muelles.espacial(), label = "segmento")
        Box(Modifier.offset(x = x).width(ancho).fillMaxHeight().clip(CircleShape).background(Colores.Egeo))
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            opciones.forEachIndexed { i, o ->
                val t by animateColorAsState(if (i == elegida) Colores.SobreEgeo else Colores.Tinta, Muelles.efecto(), label = "t")
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .pulsable(Sonido.Tic, Haptica.Tic, escala = 0.95f, rol = Role.Tab) { if (i != elegida) alElegir(i) }
                        .semantics { stateDescription = if (i == elegida) "Elegido" else "" },
                    contentAlignment = Alignment.Center,
                ) { BasicText(o, style = fuerte(14.sp, t), maxLines = 1) }
            }
        }
    }
}

/** − valor + (metas, minutos, comodines). Mantener apretado repite. */
@Composable
fun Paso(valor: String, modifier: Modifier = Modifier, que: String = "", alMenos: () -> Unit, alMas: () -> Unit) {
    Row(modifier.height(44.dp).clip(CircleShape).background(Colores.Panel2), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).repetible(alMenos).semantics { contentDescription = if (que.isEmpty()) "Menos" else "Menos $que" }, contentAlignment = Alignment.Center) {
            Icono(com.nocheconfy.kosmia.ui.tema.Iconos.menos, Colores.Tinta, tam = 18.dp)
        }
        BasicText(valor, Modifier.padding(horizontal = 6.dp), style = fuerte(15.sp))
        Box(Modifier.size(44.dp).repetible(alMas).semantics { contentDescription = if (que.isEmpty()) "Más" else "Más $que" }, contentAlignment = Alignment.Center) {
            Icono(com.nocheconfy.kosmia.ui.tema.Iconos.mas, Colores.Tinta, tam = 18.dp)
        }
    }
}

/** Tarjeta base: panel sin bordes ni sombras, esquinas de 24. */
fun Modifier.panel(color: Color = Colores.Panel, radio: Dp = 24.dp) = this.clip(RoundedCornerShape(radio)).background(color)

/** Texto de sección («Mañana», «Por horas»…). */
@Composable
fun Seccion(texto: String, modifier: Modifier = Modifier) {
    BasicText(texto, modifier.padding(top = 18.dp, bottom = 10.dp), style = fuerte(15.sp, Colores.Gris))
}
