package com.nocheconfy.kosmia.ui.piezas

import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.HoyHabito
import com.nocheconfy.kosmia.ui.Calculos
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos
import com.nocheconfy.kosmia.ui.tema.LocalMenosMovimiento
import com.nocheconfy.kosmia.ui.tema.LocalSentidos
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.Sonido
import com.nocheconfy.kosmia.ui.tema.fuerte
import com.nocheconfy.kosmia.ui.tema.pulsable
import com.nocheconfy.kosmia.ui.tema.texto
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sign

/** Lo que se puede hacer con un hábito desde una fila o una tarjeta. */
class AlHacer(
    val alternar: () -> Unit,
    val sumar: (Int) -> Unit,
    val completar: () -> Unit,
    val vaciar: () -> Unit,
    val abrir: () -> Unit,
)

/**
 * Una fila de la lista de hoy.
 * - Toca el círculo (o «+1») para marcar; mantén «+1» para seguir sumando.
 * - Desliza a la derecha para completarlo y a la izquierda para deshacer (al pasar el umbral, «tic»).
 * - Toca el resto de la fila para abrir el hábito.
 * El fondo se llena de Egeo oscuro según el progreso del día, como un vaso que se llena.
 */
@Composable
fun FilaHabito(hh: HoyHabito, subtitulo: String, al: AlHacer, modifier: Modifier = Modifier) {
    val h = hh.habito
    val densidad = LocalDensity.current
    val umbral = with(densidad) { 92.dp.toPx() }
    val sentidos = LocalSentidos.current
    val vista = LocalView.current
    val scope = rememberCoroutineScope()
    val dx = remember { Animatable(0f) }
    var crudo by remember { mutableStateOf(0f) }
    var cruzado by remember { mutableStateOf(false) }
    val lleno by animateFloatAsState(hh.progreso, Muelles.espacialLento(), label = "lleno")
    val puedeCompletar = !hh.hecho && h.tipo != Habito.Tipo.DEJAR
    val puedeDeshacer = hh.valor > 0

    fun elastico(x: Float): Float {
        val a = abs(x)
        return if (a <= umbral) x else sign(x) * (umbral + (a - umbral) * 0.3f)
    }

    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .clip(RoundedCornerShape(22.dp))
            .semantics {
                customActions = buildList {
                    if (puedeCompletar) add(CustomAccessibilityAction("Completar") { al.completar(); true })
                    if (puedeDeshacer) add(CustomAccessibilityAction("Deshacer") { al.vaciar(); true })
                }
            }
    ) {
        // lo que asoma por detrás al deslizar
        val x = dx.value
        if (x != 0f) {
            val derecha = x > 0
            val fondo = if (derecha) Colores.Egeo else Colores.Panel3
            Box(Modifier.matchParentSize().background(fondo), contentAlignment = if (derecha) Alignment.CenterStart else Alignment.CenterEnd) {
                val alcanza = (abs(x) / umbral).coerceIn(0f, 1f)
                Icono(
                    if (derecha) Iconos.hecho else Iconos.deshacer,
                    if (derecha) Colores.SobreEgeo else Colores.Tinta,
                    Modifier.padding(horizontal = 24.dp).graphicsLayer { scaleX = 0.6f + 0.4f * alcanza; scaleY = 0.6f + 0.4f * alcanza; alpha = alcanza },
                    tam = 24.dp,
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 68.dp)
                .graphicsLayer { translationX = dx.value }
                .pulsable(Sonido.Abrir, Haptica.Toque, escala = 0.985f, etiqueta = "Abrir ${h.nombre}", alPulsar = al.abrir)
                .background(Colores.Panel)
                .drawBehind {
                    if (lleno > 0.001f) drawRoundRect(Colores.EgeoNoche, size = size.copy(width = size.width * lleno.coerceIn(0f, 1f)), cornerRadius = CornerRadius(0f))
                }
                .pointerInput(h.id, puedeCompletar, puedeDeshacer) {
                    detectHorizontalDragGestures(
                        onDragStart = { crudo = dx.value; cruzado = false },
                        onDragEnd = {
                            val final = crudo
                            scope.launch { dx.animateTo(0f, spring(0.62f, 520f)) }
                            if (final > umbral && puedeCompletar) al.completar()
                            else if (final < -umbral && puedeDeshacer) al.vaciar()
                        },
                        onDragCancel = { scope.launch { dx.animateTo(0f, spring(0.62f, 520f)) } },
                    ) { cambio, cuanto ->
                        cambio.consume()
                        var nuevo = crudo + cuanto
                        if (nuevo > 0 && !puedeCompletar) nuevo = nuevo.coerceAtMost(umbral * 0.25f)
                        if (nuevo < 0 && !puedeDeshacer) nuevo = nuevo.coerceAtLeast(-umbral * 0.25f)
                        crudo = nuevo
                        val ahora = abs(crudo) > umbral && ((crudo > 0 && puedeCompletar) || (crudo < 0 && puedeDeshacer))
                        if (ahora != cruzado) {
                            cruzado = ahora
                            sentidos.oir(Sonido.Tic)
                            sentidos.sentir(if (ahora) Haptica.Umbral else Haptica.Tic, vista)
                        }
                        scope.launch { dx.snapTo(elastico(crudo)) }
                    }
                }
                .padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconoHabito(h.icono, hh.hecho)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                BasicText(h.nombre, style = fuerte(16.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(2.dp))
                TextoQueCambia(subtitulo, texto(13.sp, Colores.Gris))
            }
            Spacer(Modifier.width(10.dp))
            MarcadorDe(hh, al)
        }
    }
}

/** El icono del hábito dentro de su círculo; al hacerse, el icono se vuelve Egeo. */
@Composable
fun IconoHabito(clave: String, hecho: Boolean, tam: Dp = 40.dp, fondo: Color = Colores.Panel2) {
    val c by animateColorAsState(if (hecho) Colores.Egeo else Colores.Gris, Muelles.efecto(), label = "icono")
    Box(Modifier.size(tam).clip(CircleShape).background(fondo), contentAlignment = Alignment.Center) {
        Icono(Iconos.deHabito(clave), c, tam = tam * 0.5f)
    }
}

/** Un texto que, al cambiar, sube y se cambia por el nuevo (6 de 8 → 7 de 8). */
@Composable
fun TextoQueCambia(t: String, estilo: androidx.compose.ui.text.TextStyle, modifier: Modifier = Modifier, lineas: Int = 1) {
    val menos = LocalMenosMovimiento.current
    AnimatedContent(
        targetState = t,
        modifier = modifier,
        transitionSpec = {
            if (menos) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            else (slideInVertically(Muelles.espacial(IntOffset.VisibilityThreshold)) { it / 2 } + fadeIn(Muelles.efecto()))
                .togetherWith(slideOutVertically(Muelles.espacial(IntOffset.VisibilityThreshold)) { -it / 2 } + fadeOut(Muelles.efectoRapido()))
        },
        label = "texto",
    ) { BasicText(it, style = estilo, maxLines = lineas, overflow = TextOverflow.Ellipsis) }
}

/** El control de la derecha según el tipo de hábito. */
@Composable
fun MarcadorDe(hh: HoyHabito, al: AlHacer) {
    val h = hh.habito
    when {
        h.tipo == Habito.Tipo.DEJAR -> MarcadorDejar(hh.valor > 0, hh.racha, al.alternar)
        (h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO) && !hh.hecho -> {
            val paso = Calculos.paso(h)
            Box(
                Modifier
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(Colores.Panel3)
                    .repetible { al.sumar(paso) }
                    .semantics { contentDescription = "Sumar $paso a ${h.nombre}" }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) { BasicText("+$paso", style = fuerte(15.sp)) }
        }
        else -> Marcador(hh.hecho, if (h.tipo == Habito.Tipo.SI_NO) al.alternar else al.vaciar, h.nombre)
    }
}

/**
 * El círculo de «hecho»: al marcarlo se llena de Egeo con un rebote, el visto se dibuja de izquierda
 * a derecha y saltan chispas. Al desmarcarlo se vacía sin rebote.
 */
@Composable
fun Marcador(hecho: Boolean, alPulsar: () -> Unit, nombre: String, tam: Dp = 40.dp) {
    val menos = LocalMenosMovimiento.current
    val escala = remember { Animatable(1f) }
    val trazo = remember { Animatable(if (hecho) 1f else 0f) }
    var disparo by remember { mutableIntStateOf(0) }
    var antes by remember { mutableStateOf(hecho) }
    LaunchedEffect(hecho) {
        if (hecho == antes) return@LaunchedEffect
        antes = hecho
        if (menos) { trazo.snapTo(if (hecho) 1f else 0f); return@LaunchedEffect }
        if (hecho) {
            disparo++
            launch { escala.snapTo(0.72f); escala.animateTo(1f, Muelles.rebote()) }
            trazo.snapTo(0f)
            trazo.animateTo(1f, tween(320, 60, com.nocheconfy.kosmia.ui.tema.Curvas.llegar))
        } else {
            launch { escala.snapTo(0.9f); escala.animateTo(1f, Muelles.efecto()) }
            trazo.animateTo(0f, tween(140))
        }
    }
    val fondo by animateColorAsState(if (hecho) Colores.Egeo else Colores.Panel3, Muelles.efecto(), label = "marcador")
    val ruta = remember { Path() }
    val trozo = remember { Path() }
    val medida = remember { PathMeasure() }
    Box(
        Modifier
            .size(tam)
            .chispas(disparo, Colores.Egeo)
            .graphicsLayer { scaleX = escala.value; scaleY = escala.value }
            .pulsable(null, null, escala = 0.88f, etiqueta = if (hecho) "Desmarcar $nombre" else "Marcar $nombre", alPulsar = alPulsar)
            .semantics { stateDescription = if (hecho) "Hecho" else "Sin hacer" }
            .clip(CircleShape)
            .background(fondo),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val p = trazo.value
            if (p <= 0f) return@Canvas
            val u = size.width / 24f
            ruta.reset()
            ruta.moveTo(7.2f * u, 12.4f * u)
            ruta.lineTo(10.6f * u, 15.8f * u)
            ruta.lineTo(17f * u, 8.8f * u)
            medida.setPath(ruta, false)
            trozo.reset()
            medida.getSegment(0f, medida.length * p, trozo, true)
            drawPath(trozo, Colores.SobreEgeo, style = Stroke(2.4f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Para «dejar de»: muestra los días sin caer; si hoy has caído, se pone en rojo suave con una ×. */
@Composable
fun MarcadorDejar(caido: Boolean, dias: Int, alPulsar: () -> Unit) {
    val borde by animateColorAsState(if (caido) Colores.Aviso else Colores.EgeoMedio, Muelles.efecto(), label = "borde")
    Box(
        Modifier
            .size(40.dp)
            .pulsable(null, null, escala = 0.88f, etiqueta = if (caido) "Quitar la caída de hoy" else "Hoy he caído", alPulsar = alPulsar)
            .semantics { stateDescription = if (caido) "Hoy has caído" else "$dias días sin" }
            .clip(CircleShape)
            .drawBehind { drawCircle(borde, radius = size.minDimension / 2 - 1.5.dp.toPx(), style = Stroke(2.dp.toPx())) },
        contentAlignment = Alignment.Center,
    ) {
        if (caido) Icono(Iconos.cerrar, Colores.Aviso, tam = 18.dp)
        else BasicText(dias.coerceAtMost(999).toString(), style = fuerte(14.sp, Colores.Egeo))
    }
}

/** Barra de progreso fina (tarjetas, «lo siguiente»). */
@Composable
fun Barra(progreso: Float, modifier: Modifier = Modifier, fondo: Color = Colores.Panel3, color: Color = Colores.Egeo, alto: Dp = 6.dp) {
    val p by animateFloatAsState(progreso.coerceIn(0f, 1f), Muelles.espacialLento(), label = "barra")
    Canvas(modifier.fillMaxWidth().height(alto)) {
        val r = CornerRadius(size.height / 2)
        drawRoundRect(fondo, cornerRadius = r)
        if (p > 0f) drawRoundRect(color, size = size.copy(width = (size.width * p).coerceAtLeast(size.height)), cornerRadius = r)
    }
}

