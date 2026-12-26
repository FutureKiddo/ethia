package com.nocheconfy.kosmia.ui.pantallas

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.HoyHabito
import com.nocheconfy.kosmia.logica.Libro
import com.nocheconfy.kosmia.logica.Progreso
import com.nocheconfy.kosmia.logica.Rachas
import com.nocheconfy.kosmia.ui.Ambiente
import com.nocheconfy.kosmia.ui.Calculos
import com.nocheconfy.kosmia.ui.HojaAbierta
import com.nocheconfy.kosmia.ui.Textos
import com.nocheconfy.kosmia.ui.piezas.Barra
import com.nocheconfy.kosmia.ui.piezas.BotonRedondo
import com.nocheconfy.kosmia.ui.piezas.Etiqueta
import com.nocheconfy.kosmia.ui.piezas.IconoHabito
import com.nocheconfy.kosmia.ui.piezas.Pildora
import com.nocheconfy.kosmia.ui.piezas.PildoraOscura
import com.nocheconfy.kosmia.ui.piezas.RELLENO_PILDORA
import com.nocheconfy.kosmia.ui.piezas.anchoPildora
import com.nocheconfy.kosmia.ui.piezas.Sello
import com.nocheconfy.kosmia.ui.piezas.chispas
import com.nocheconfy.kosmia.ui.piezas.panel
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Contador
import com.nocheconfy.kosmia.ui.tema.Curvas
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos
import com.nocheconfy.kosmia.ui.tema.LocalBucles
import com.nocheconfy.kosmia.ui.tema.LocalMenosMovimiento
import com.nocheconfy.kosmia.ui.tema.LocalSentidos
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.Sonido
import com.nocheconfy.kosmia.ui.tema.cifras
import com.nocheconfy.kosmia.ui.tema.fuerte
import com.nocheconfy.kosmia.ui.tema.texto
import com.nocheconfy.kosmia.ui.tema.titulo
import kotlinx.coroutines.launch
import java.time.LocalTime
import kotlin.math.abs

/**
 * UNA A UNA: lo que queda de hoy como un montón de cartas. Desliza a la derecha (o «Hecho») para
 * hacerlo; a la izquierda para dejarlo para luego (vuelve al final del montón). Las de detrás suben
 * a su sitio con un muelle. Al acabar, el sello.
 */
@Composable
fun PantallaUnaAUna(amb: Ambiente) {
    val acc = amb.acc
    val nav = amb.nav
    val libro by acc.libro.collectAsState()
    val hoy = acc.hoy()
    val dia = remember(libro, hoy) { Progreso.dia(libro, hoy) }
    val cola = remember {
        mutableStateListOf<String>().apply {
            addAll(Progreso.dia(acc.libro.value, hoy).pendientes.sortedBy { Calculos.horaDe(it.habito) ?: LocalTime.MAX }.map { it.habito.id })
        }
    }
    val total = remember { cola.size }
    var hechos by remember { mutableIntStateOf(0) }
    val sentidos = LocalSentidos.current
    val vista = LocalView.current
    val scope = rememberCoroutineScope()
    val dx = remember { Animatable(0f) }
    var ancho by remember { mutableStateOf(1000f) }
    var ocupado by remember { mutableStateOf(false) }

    // si algo se hace desde fuera (un aviso), sale del montón
    LaunchedEffect(dia) { cola.removeAll { id -> dia.habitos.none { it.habito.id == id && !it.hecho } } }

    /** La carta de arriba sale volando hacia [lado] (1 derecha, -1 izquierda) y luego pasa [despues]. */
    fun lanzar(lado: Int, despues: () -> Unit) {
        if (ocupado || cola.isEmpty()) return
        ocupado = true
        scope.launch {
            sentidos.oir(Sonido.Deslizar)
            dx.animateTo(lado * ancho * 1.25f, tween(240, easing = Curvas.irse))
            despues()
            dx.snapTo(0f)
            ocupado = false
        }
    }

    fun hecho() {
        val id = cola.firstOrNull() ?: return
        val h = libro.habito(id) ?: return
        lanzar(1) {
            cola.remove(id)
            hechos++
            amb.hacer.completar(h, hoy)
        }
    }

    fun luego() {
        val id = cola.firstOrNull() ?: return
        lanzar(-1) { cola.remove(id); cola.add(id) }
    }

    fun en30() {
        val id = cola.firstOrNull() ?: return
        val h = libro.habito(id) ?: return
        lanzar(-1) {
            cola.remove(id)
            acc.luego(h)
            nav.avisar("Te lo recuerdo a las ${Textos.hora(acc.ahora().plusMinutes(30))}")
        }
    }

    fun comodin() {
        val id = cola.firstOrNull() ?: return
        val h = libro.habito(id) ?: return
        lanzar(-1) {
            cola.remove(id)
            acc.nota(h, hoy, "Comodín")
            sentidos.sentir(Haptica.Confirmar, vista)
            nav.avisar("Comodín usado: tu racha sigue.")
        }
    }

    Column(Modifier.fillMaxSize().padding(rellenoPagina(abajo = 16.dp))) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BotonRedondo(Iconos.atras, "Volver", sonido = Sonido.Cerrar) { nav.volver() }
            Spacer(Modifier.weight(1f))
            Rayas(total, hechos)
            Spacer(Modifier.weight(1f))
            BotonRedondo(Iconos.mas, "Nuevo hábito", sonido = Sonido.Abrir) { nav.hoja = HojaAbierta.Nuevo() }
        }
        Spacer(Modifier.height(18.dp))
        BasicText(
            when {
                cola.isEmpty() -> " "
                cola.size == 1 -> "Queda 1 para hoy · lo último"
                else -> "Quedan ${cola.size} para hoy · lo siguiente"
            },
            style = texto(15.sp, Colores.Gris),
        )
        Spacer(Modifier.height(14.dp))
        AnimatedContent(
            targetState = cola.isEmpty(),
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = { (fadeIn(tween(300, 150)) + scaleIn(Muelles.espacial(), initialScale = 0.92f)) togetherWith fadeOut(tween(150)) },
            label = "montón",
        ) { vacia ->
            if (vacia) {
                Final(hechos, total) { nav.aHoy() }
            } else {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val anchoPx = with(LocalDensity.current) { maxWidth.toPx() }
                    LaunchedEffect(anchoPx) { ancho = anchoPx }
                    val umbral = anchoPx * 0.28f
                    var cruzado by remember { mutableStateOf(false) }
                    cola.take(3).asReversed().forEach { id ->
                        key(id) {
                            val pos = cola.indexOf(id)
                            val hh = dia.habitos.firstOrNull { it.habito.id == id }
                            val p by animateFloatAsState(pos.toFloat().coerceAtLeast(0f), Muelles.espacial(), label = "pos")
                            if (hh != null && pos >= 0) {
                                val arriba = pos == 0
                                val salto = with(LocalDensity.current) { 14.dp.toPx() }
                                Carta(
                                    hh, libro, hoy,
                                    color = lerp(Colores.Panel, Colores.Hondo, (p / 2f).coerceIn(0f, 1f)),
                                    arrastre = if (arriba) dx.value / umbral else 0f,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(bottom = 28.dp)
                                        .graphicsLayer {
                                            val e = 1f - 0.05f * p
                                            scaleX = e; scaleY = e
                                            translationY = salto * p * 1.4f + if (arriba) -abs(dx.value) * 0.04f else 0f
                                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                                            if (arriba) {
                                                translationX = dx.value
                                                rotationZ = dx.value / anchoPx * 14f
                                            }
                                            alpha = if (p > 2.6f) 0f else 1f
                                        }
                                        .let { m ->
                                            if (!arriba) m else m
                                                .semantics {
                                                    customActions = listOf(
                                                        CustomAccessibilityAction("Hecho") { hecho(); true },
                                                        CustomAccessibilityAction("Luego") { luego(); true },
                                                    )
                                                }
                                                .draggable(
                                                    rememberDraggableState { d ->
                                                        if (ocupado) return@rememberDraggableState
                                                        scope.launch { dx.snapTo(dx.value + d) }
                                                        val ahora = abs(dx.value + d) > umbral
                                                        if (ahora != cruzado) {
                                                            cruzado = ahora
                                                            sentidos.oir(Sonido.Tic)
                                                            sentidos.sentir(if (ahora) Haptica.Umbral else Haptica.Tic, vista)
                                                        }
                                                    },
                                                    Orientation.Horizontal,
                                                    onDragStarted = { cruzado = false },
                                                    onDragStopped = { v ->
                                                        when {
                                                            dx.value > umbral || v > 2200f -> hecho()
                                                            dx.value < -umbral || v < -2200f -> luego()
                                                            else -> dx.animateTo(0f, Muelles.espacialRapido())
                                                        }
                                                    },
                                                )
                                        },
                                )
                            }
                        }
                    }
                }
            }
        }
        if (cola.isNotEmpty()) {
            val h = cola.firstOrNull()?.let { libro.habito(it) }
            val libres = h?.let { Calculos.comodinesLibres(libro, it, hoy) } ?: 0
            Pildora("Hecho", Modifier.fillMaxWidth(), icono = Iconos.hecho, alto = 60.dp, sonido = null, haptica = Haptica.Toque) { hecho() }
            Spacer(Modifier.height(10.dp))
            // Los dos uno al lado del otro solo si caben enteros: si no, con menos aire a los lados y, si
            // tampoco, uno debajo del otro (letra grande, o el A57 con 384 dp, donde salía «Sin como…»).
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val mitad = (maxWidth - 10.dp) / 2
                val letraGrande = LocalDensity.current.fontScale > 1.15f
                // se mide el más largo de los dos textos del comodín, para que no salte al gastarlo
                val anchoTexto = listOf("En 30 min", "Usar comodín", "Sin comodín").maxOf { anchoPildora(it, conIcono = true, relleno = 0.dp) }
                fun caben(relleno: Dp) = anchoTexto + relleno * 2 <= mitad
                val relleno: Dp? = when {
                    letraGrande -> null
                    caben(RELLENO_PILDORA) -> RELLENO_PILDORA
                    caben(14.dp) -> 14.dp
                    else -> null
                }
                val luego: @Composable (Modifier, Dp) -> Unit = { m, r -> PildoraOscura("En 30 min", m, icono = Iconos.reloj, sonido = null, relleno = r) { en30() } }
                val comodinBoton: @Composable (Modifier, Dp) -> Unit = { m, r ->
                    PildoraOscura(if (libres > 0) "Usar comodín" else "Sin comodín", m, icono = Iconos.estrella, habilitado = libres > 0, sonido = null, relleno = r) { comodin() }
                }
                if (relleno == null) Column {
                    luego(Modifier.fillMaxWidth(), RELLENO_PILDORA)
                    Spacer(Modifier.height(10.dp))
                    comodinBoton(Modifier.fillMaxWidth(), RELLENO_PILDORA)
                } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    luego(Modifier.weight(1f), relleno)
                    comodinBoton(Modifier.weight(1f), relleno)
                }
            }
        }
    }
}

/** Las rayitas de arriba: una por carta; se llenan de Egeo según las haces. */
@Composable
private fun Rayas(total: Int, hechos: Int) {
    if (total == 0) return
    val n = total.coerceAtMost(10)
    val llenas = if (total <= 10) hechos else Math.round(hechos * 10f / total)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(n) { i ->
            val c by animateColorAsState(if (i < llenas) Colores.Egeo else Colores.Apagado, Muelles.efecto(), label = "raya")
            val w by animateFloatAsState(if (i == llenas) 30f else 22f, Muelles.espacial(), label = "ancho")
            Box(Modifier.size(w.dp, 6.dp).clip(RoundedCornerShape(3.dp)).background(c))
        }
    }
}

/** Una carta del montón. [arrastre] va de -1 a 1 (pasado el umbral) y enseña el sello de «Hecho» o «Luego». */
@Composable
private fun Carta(hh: HoyHabito, libro: Libro, hoy: java.time.LocalDate, color: androidx.compose.ui.graphics.Color, arrastre: Float, modifier: Modifier) {
    val h = hh.habito
    val racha = remember(libro, h.id) { Rachas.actual(libro, h, hoy) }
    val mejor = remember(libro, h.id) { Rachas.mejor(libro, h, hoy) }
    val mes = remember(libro, h.id) { Calculos.mes(libro, h, hoy) }
    val tamNombre = when {
        h.nombre.length <= 14 -> 54.sp
        h.nombre.length <= 26 -> 42.sp
        else -> 32.sp
    }
    Box(modifier) {
        Column(Modifier.fillMaxSize().panel(color, 32.dp).padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconoHabito(h.icono, false, tam = 56.dp, fondo = Colores.Panel3)
                Spacer(Modifier.weight(1f))
                Etiqueta(Textos.cuando(h), fondo = Colores.Panel3)
            }
            Spacer(Modifier.weight(1f))
            BasicText(h.nombre, style = titulo(tamNombre), maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (h.motivo.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                BasicText(h.motivo, style = texto(16.sp, Colores.Tinta2), maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
            if (h.tipo == Habito.Tipo.CANTIDAD || h.tipo == Habito.Tipo.TIEMPO) {
                Spacer(Modifier.height(14.dp))
                BasicText(Textos.subtitulo(hh), style = fuerte(15.sp, Colores.Tinta))
                Spacer(Modifier.height(8.dp))
                Barra(hh.progreso)
            }
            Spacer(Modifier.weight(1f))
            Row(Modifier.fillMaxWidth()) {
                Dato(racha, if (h.tipo == Habito.Tipo.DEJAR) "días sin" else "días seguidos", Modifier.weight(1f))
                Dato(mejor, "tu mejor racha", Modifier.weight(1f))
                Dato(mes, "este mes", Modifier.weight(1f), "%")
            }
            Spacer(Modifier.height(16.dp))
            Ultimos(libro, h, hoy)
        }
        // los sellos que asoman al arrastrar
        if (arrastre > 0.05f) Sellito("HECHO", Colores.Egeo, Colores.SobreEgeo, arrastre, Modifier.align(Alignment.TopStart).padding(22.dp, 92.dp), -10f)
        if (arrastre < -0.05f) Sellito("LUEGO", Colores.Panel3, Colores.Tinta, -arrastre, Modifier.align(Alignment.TopEnd).padding(22.dp, 92.dp), 10f)
    }
}

@Composable
private fun Sellito(t: String, fondo: androidx.compose.ui.graphics.Color, tinta: androidx.compose.ui.graphics.Color, cuanto: Float, modifier: Modifier, giro: Float) {
    val c = cuanto.coerceIn(0f, 1f)
    BasicText(
        t,
        modifier
            .graphicsLayer { alpha = c; rotationZ = giro; scaleX = 0.8f + 0.2f * c; scaleY = 0.8f + 0.2f * c }
            .clip(RoundedCornerShape(14.dp))
            .background(fondo)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        style = titulo(22.sp, tinta),
    )
}

@Composable
private fun Dato(valor: Int, que: String, modifier: Modifier = Modifier, unidad: String = "") {
    Column(modifier) {
        Contador(valor, cifras(34.sp), formato = { if (unidad.isEmpty()) "$it" else "$it $unidad" })
        BasicText(que, style = texto(12.sp, Colores.Gris), maxLines = 1)
    }
}

/** Los últimos 14 días del hábito en cuadraditos (Egeo = hecho). */
@Composable
private fun Ultimos(libro: Libro, h: Habito, hoy: java.time.LocalDate) {
    val dias = remember(libro, h.id) {
        (13 downTo 0).map { a ->
            val d = hoy.minusDays(a.toLong())
            when {
                !h.toca(d) -> null
                a == 0 -> h.progreso(libro.valor(h.id, d)) >= 1f
                else -> h.cumple(libro.valor(h.id, d))
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        dias.forEach { d ->
            Box(
                Modifier
                    .weight(1f)
                    .height(18.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(
                        when (d) {
                            true -> Colores.Egeo
                            false -> Colores.Panel3
                            null -> Colores.Panel2
                        }
                    )
            )
        }
    }
}

/** Ya no queda nada: el sello aparece girando y se queda dando vueltas muy despacio. */
@Composable
private fun Final(hechos: Int, total: Int, volver: () -> Unit) {
    val menos = LocalMenosMovimiento.current
    val bucles = LocalBucles.current
    val m = remember { Animatable(if (menos) 1f else 0f) }
    LaunchedEffect(Unit) { if (!menos) m.animateTo(1f, Muelles.rebote()) }
    val giro = if (bucles) {
        rememberInfiniteTransition(label = "giro").animateFloat(0f, 360f, infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart), label = "g").value
    } else 0f
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(Modifier.size(190.dp).chispas(if (hechos > 0) 1 else 0, Colores.Egeo, 2f), contentAlignment = Alignment.Center) {
            Sello(m.value, Colores.Egeo, Modifier.size(190.dp).graphicsLayer { val e = 0.5f + 0.5f * m.value; scaleX = e; scaleY = e }, giro = giro - 40f * (1f - m.value))
            Icono(Iconos.hecho, Colores.SobreEgeo, Modifier.graphicsLayer { alpha = m.value.coerceIn(0f, 1f) }, tam = 72.dp)
        }
        Spacer(Modifier.height(30.dp))
        BasicText(if (total == 0) "Nada pendiente" else "Ya está todo", style = titulo(44.sp))
        Spacer(Modifier.height(8.dp))
        BasicText(
            when {
                total == 0 -> "Hoy no quedaba nada por hacer."
                hechos == total -> "Has hecho $hechos de una tirada."
                else -> "Has hecho $hechos; lo demás, luego."
            },
            style = texto(16.sp, Colores.Gris),
        )
        Spacer(Modifier.height(30.dp))
        Pildora("Volver a Hoy", Modifier.width(220.dp), sonido = Sonido.Cerrar) { volver() }
    }
}
