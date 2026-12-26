package com.nocheconfy.kosmia.ui

import android.view.View
import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.Habito
import com.nocheconfy.kosmia.logica.Progreso
import com.nocheconfy.kosmia.logica.Rachas
import com.nocheconfy.kosmia.ui.pantallas.HojaEditar
import com.nocheconfy.kosmia.ui.pantallas.HojaNuevo
import com.nocheconfy.kosmia.ui.pantallas.HojaTraer
import com.nocheconfy.kosmia.ui.pantallas.PantallaAjustes
import com.nocheconfy.kosmia.ui.pantallas.PantallaDetalle
import com.nocheconfy.kosmia.ui.pantallas.PantallaDia
import com.nocheconfy.kosmia.ui.pantallas.PantallaHabitos
import com.nocheconfy.kosmia.ui.pantallas.PantallaHoy
import com.nocheconfy.kosmia.ui.pantallas.PantallaSemana
import com.nocheconfy.kosmia.ui.pantallas.PantallaUnaAUna
import com.nocheconfy.kosmia.ui.piezas.Aviso
import com.nocheconfy.kosmia.ui.piezas.AvisoAbajo
import com.nocheconfy.kosmia.ui.piezas.Hoja
import com.nocheconfy.kosmia.ui.piezas.MeandroRacha
import com.nocheconfy.kosmia.ui.piezas.Sello
import com.nocheconfy.kosmia.ui.piezas.chispas
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos
import com.nocheconfy.kosmia.ui.tema.LocalMenosMovimiento
import com.nocheconfy.kosmia.ui.tema.LocalSentidos
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.Sentidos
import com.nocheconfy.kosmia.ui.tema.Sonido
import com.nocheconfy.kosmia.ui.tema.texto
import com.nocheconfy.kosmia.ui.tema.titulo
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Las pantallas. Hoy es el centro (sin barra de pestañas): todo lo demás se abre desde Hoy y vuelve con la flecha. */
sealed interface Ruta {
    val nivel: Int
    data object Hoy : Ruta { override val nivel = 0 }
    data object UnaAUna : Ruta { override val nivel = 1 }
    data object Dia : Ruta { override val nivel = 1 }
    data object Habitos : Ruta { override val nivel = 1 }
    data object Semana : Ruta { override val nivel = 1 }
    data object Ajustes : Ruta { override val nivel = 1 }
    data class Detalle(val id: String) : Ruta { override val nivel = 2 }
}

sealed interface HojaAbierta {
    data class Nuevo(val texto: String = "") : HojaAbierta
    data class Editar(val id: String) : HojaAbierta
    /** Hábitos que llegan de otra app (Glaux, una copia): se enseñan y se traen solo si dices que sí. */
    data class Traer(val json: String) : HojaAbierta
}

@Stable
class Navegacion(inicio: List<Ruta>) {
    val pila = mutableStateListOf<Ruta>().apply { addAll(inicio.ifEmpty { listOf(Ruta.Hoy) }) }
    var hoja by mutableStateOf<HojaAbierta?>(null)
    var aviso by mutableStateOf<Aviso?>(null)
    /** Sube cada vez que se cierra el día (sale la celebración). */
    var celebrar by mutableIntStateOf(0)
    /** Lo que llega compartido de otra app («Leer 20 min L X V»). */
    var compartido by mutableStateOf("")

    val actual: Ruta get() = pila.last()

    fun ir(r: Ruta) { if (pila.last() != r) pila.add(r) }
    fun volver(): Boolean = if (pila.size > 1) { pila.removeAt(pila.lastIndex); true } else false
    fun aHoy() { while (pila.size > 1) pila.removeAt(pila.lastIndex) }
    fun avisar(texto: String, accion: String? = null, alAccion: (() -> Unit)? = null) { aviso = Aviso(texto, accion, alAccion) }
}

/**
 * Marcar con sonido: cada acción sobre un hábito suena y vibra según lo que haya cambiado de verdad
 * (hecho, deshecho, día cerrado, racha redonda). Los «tic» intermedios los pone el propio gesto.
 */
class Hacer(
    private val acc: Acciones,
    private val sentidos: Sentidos,
    private val vista: () -> View?,
    private val nav: Navegacion,
) {
    private fun con(h: Habito, fecha: LocalDate, accion: () -> Unit) {
        val l0 = acc.libro.value
        val antes = h.cumple(l0.valor(h.id, fecha))
        val d0 = Progreso.dia(l0, fecha)
        accion()
        val l1 = acc.libro.value
        val despues = h.cumple(l1.valor(h.id, fecha))
        val d1 = Progreso.dia(l1, fecha)
        val cerrado = d1.total > 0 && d1.hechos == d1.total && !(d0.total > 0 && d0.hechos == d0.total)
        val racha = if (!antes && despues && h.tipo != Habito.Tipo.DEJAR) Rachas.actual(l1, h, fecha) else 0
        when {
            cerrado -> {
                sentidos.oir(Sonido.Dia); sentidos.sentir(Haptica.Confirmar, vista())
                if (fecha == acc.hoy()) nav.celebrar++
            }
            racha in REDONDAS -> {
                sentidos.oir(Sonido.Racha); sentidos.sentir(Haptica.Confirmar, vista())
                nav.avisar("${h.nombre}: $racha días seguidos")
            }
            !antes && despues -> { sentidos.oir(Sonido.Marcar); sentidos.sentir(Haptica.Confirmar, vista()) }
            antes && !despues -> { sentidos.oir(Sonido.Desmarcar); sentidos.sentir(Haptica.Rechazar, vista()) }
        }
    }

    fun alternar(h: Habito, fecha: LocalDate) = con(h, fecha) {
        acc.marcar(h, fecha, 1)
        if (h.tipo == Habito.Tipo.DEJAR && acc.libro.value.valor(h.id, fecha) > 0) {
            nav.avisar("Apuntado: hoy has caído. Mañana empiezas otra vez.", "Deshacer") { acc.poner(h, fecha, 0) }
        }
    }

    fun sumar(h: Habito, fecha: LocalDate, n: Int) = con(h, fecha) { acc.marcar(h, fecha, n) }

    fun completar(h: Habito, fecha: LocalDate) = con(h, fecha) {
        acc.poner(h, fecha, when (h.tipo) { Habito.Tipo.DEJAR -> 0; Habito.Tipo.SI_NO -> 1; else -> h.meta })
    }

    fun vaciar(h: Habito, fecha: LocalDate) {
        val antes = acc.libro.value.valor(h.id, fecha)
        con(h, fecha) { acc.poner(h, fecha, 0) }
        if (antes > 0 && h.tipo != Habito.Tipo.SI_NO) nav.avisar("${h.nombre}: vuelto a 0", "Deshacer") { acc.poner(h, fecha, antes) }
    }

    companion object {
        val REDONDAS = setOf(7, 14, 21, 30, 50, 75, 100, 150, 200, 365, 500, 1000)
    }
}

/** Para que la tarjeta de un hábito «crezca» hasta su página (transición de forma compartida). */
@OptIn(ExperimentalSharedTransitionApi::class)
class Compartido(val transicion: SharedTransitionScope, val visible: AnimatedVisibilityScope)

val LocalCompartido = compositionLocalOf<Compartido?> { null }

@OptIn(ExperimentalSharedTransitionApi::class)
private val Crecer = BoundsTransform { _, _ -> spring(0.86f, 360f, Rect.VisibilityThreshold) }

/** Ancho máximo de una página (tabletas y móviles girados). */
val ANCHO_MAXIMO = 720.dp

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.compartido(clave: String, forma: Shape = RoundedCornerShape(26.dp)): Modifier {
    val c = LocalCompartido.current ?: return this
    if (LocalMenosMovimiento.current) return this
    return with(c.transicion) {
        this@compartido.sharedBounds(
            rememberSharedContentState(clave),
            c.visible,
            boundsTransform = Crecer,
            clipInOverlayDuringTransition = OverlayClip(forma),
        )
    }
}

/** Un elemento que viaja de una pantalla a otra sin cambiar de forma (el icono, el nombre). */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun Modifier.viaja(clave: String): Modifier {
    val c = LocalCompartido.current ?: return this
    if (LocalMenosMovimiento.current) return this
    return with(c.transicion) { this@viaja.sharedElement(rememberSharedContentState(clave), c.visible, boundsTransform = Crecer) }
}

/** Sin estado observable a propósito: solo lo lee la transición al cambiar de pantalla. */
private class Sentido(var tam: Int) {
    var adelante = true
    fun mirar(nuevo: Int) { if (nuevo != tam) { adelante = nuevo > tam; tam = nuevo } }
}

/** Todo lo que las pantallas necesitan. */
class Ambiente(val acc: Acciones, val hacer: Hacer, val nav: Navegacion)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppKosmia(acc: Acciones, nav: Navegacion = remember { Navegacion(listOf(Ruta.Hoy)) }) {
    val sentidos = LocalSentidos.current
    val vista = LocalView.current
    val menos = LocalMenosMovimiento.current
    val hacer = remember(acc, nav) { Hacer(acc, sentidos, { vista }, nav) }
    val amb = remember(acc, nav) { Ambiente(acc, hacer, nav) }
    val scope = rememberCoroutineScope()
    val densidad = LocalDensity.current

    // el gesto «atrás» predictivo: mientras arrastras, la pantalla se encoge y se separa del borde
    val atras = remember { Animatable(0f) }
    var borde by remember { mutableIntStateOf(BackEventCompat.EDGE_LEFT) }
    var arrastrada by remember { mutableStateOf<Ruta?>(null) }
    // hacia dónde vamos: si la pila crece, adelante (entra por la derecha); si mengua, atrás
    val sentido = remember { Sentido(nav.pila.size) }
    sentido.mirar(nav.pila.size)

    PredictiveBackHandler(enabled = nav.pila.size > 1 && nav.hoja == null) { progreso ->
        arrastrada = nav.actual
        try {
            progreso.collect { e ->
                borde = e.swipeEdge
                atras.snapTo(e.progress)
            }
            sentidos.oir(Sonido.Cerrar)
            nav.volver()
            scope.launch { delay(450); atras.snapTo(0f); arrastrada = null }
        } catch (e: CancellationException) {
            scope.launch { atras.animateTo(0f, Muelles.espacialRapido()); arrastrada = null }
            throw e
        }
    }
    BackHandler(enabled = nav.hoja != null) { nav.hoja = null }

    Box(Modifier.fillMaxSize().background(Colores.Fondo)) {
        SharedTransitionLayout(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = nav.actual,
                transitionSpec = {
                    val detalle = (initialState is Ruta.Habitos && targetState is Ruta.Detalle) || (initialState is Ruta.Detalle && targetState is Ruta.Habitos)
                    when {
                        menos -> fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        detalle -> fadeIn(tween(260, 80)) togetherWith fadeOut(tween(180))
                        sentido.adelante -> (slideInHorizontally(Muelles.pantalla) { it / 4 } + fadeIn(tween(230, 50)))
                            .togetherWith(slideOutHorizontally(Muelles.pantalla) { -it / 10 } + fadeOut(tween(150)) + scaleOut(tween(300), targetScale = 0.96f))
                        else -> (slideInHorizontally(Muelles.pantalla) { -it / 10 } + fadeIn(tween(230)) + scaleIn(Muelles.espacial(), initialScale = 0.96f))
                            .togetherWith(slideOutHorizontally(Muelles.pantalla) { it / 4 } + fadeOut(tween(170)))
                    }
                },
                contentKey = { it.toString() },
                label = "pantallas",
            ) { ruta ->
                val encoger = with(densidad) { 24.dp.toPx() }
                Box(
                    Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            if (ruta == arrastrada && atras.value > 0f) {
                                val p = atras.value
                                val e = 1f - 0.1f * p
                                scaleX = e; scaleY = e
                                translationX = (if (borde == BackEventCompat.EDGE_LEFT) 1f else -1f) * encoger * p
                                shape = RoundedCornerShape(32.dp * p)
                                clip = true
                            }
                        }
                        .background(Colores.Fondo)
                ) {
                    CompositionLocalProvider(LocalCompartido provides Compartido(this@SharedTransitionLayout, this@AnimatedContent)) {
                        // en tableta la página no se estira: columna centrada, como un móvil grande
                        Box(Modifier.fillMaxSize().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = ANCHO_MAXIMO)) {
                            when (ruta) {
                                Ruta.Hoy -> PantallaHoy(amb)
                                Ruta.UnaAUna -> PantallaUnaAUna(amb)
                                Ruta.Dia -> PantallaDia(amb)
                                Ruta.Habitos -> PantallaHabitos(amb)
                                Ruta.Semana -> PantallaSemana(amb)
                                Ruta.Ajustes -> PantallaAjustes(amb)
                                is Ruta.Detalle -> PantallaDetalle(amb, ruta.id)
                            }
                        }
                    }
                }
            }
        }

        Celebracion(nav.celebrar)

        val hoja = nav.hoja
        var ultimaHoja by remember { mutableStateOf(hoja) }
        if (hoja != null) ultimaHoja = hoja
        Hoja(hoja != null, alCerrar = { nav.hoja = null }) {
            when (val h = ultimaHoja) {
                is HojaAbierta.Nuevo -> HojaNuevo(amb, h.texto)
                is HojaAbierta.Editar -> HojaEditar(amb, h.id)
                is HojaAbierta.Traer -> HojaTraer(amb, h.json)
                null -> {}
            }
        }
        AvisoAbajo(nav.aviso) { nav.aviso = null }
    }
}

/**
 * «Día cerrado»: el sello de 9 lados aparece girando desde el centro con chispas, la greca se
 * dibuja debajo y todo se va solo. No tapa nada (no se puede tocar).
 */
@Composable
private fun Celebracion(veces: Int) {
    val menos = LocalMenosMovimiento.current
    var visible by remember { mutableStateOf(false) }
    val m = remember { Animatable(0f) }
    LaunchedEffect(veces) {
        if (veces == 0) return@LaunchedEffect
        visible = true
        if (menos) { m.snapTo(1f); delay(1400) } else {
            m.snapTo(0f)
            m.animateTo(1f, Muelles.rebote())
            delay(900)
        }
        visible = false
    }
    AnimatedVisibility(visible, enter = fadeIn(Muelles.efecto()), exit = fadeOut(tween(380)), modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Colores.Fondo.copy(alpha = 0.72f)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(168.dp).chispas(veces, Colores.Egeo, alcance = 2.1f), contentAlignment = Alignment.Center) {
                    Sello(m.value.coerceIn(0f, 1f), Colores.Egeo, Modifier.size(168.dp).graphicsLayer {
                        val e = 0.4f + 0.6f * m.value
                        scaleX = e; scaleY = e
                    }, giro = -30f + 30f * m.value)
                    Icono(Iconos.hecho, Colores.SobreEgeo, Modifier.graphicsLayer { alpha = ((m.value - 0.4f) / 0.6f).coerceIn(0f, 1f) }, tam = 64.dp)
                }
                Spacer(Modifier.height(26.dp))
                BasicText("Día cerrado", style = titulo(40.sp))
                Spacer(Modifier.height(6.dp))
                BasicText("Todo hecho. Mañana, más.", style = texto(16.sp, Colores.Gris))
                Spacer(Modifier.height(18.dp))
                MeandroRacha(List(7) { true }, alto = 16.dp)
            }
        }
    }
}
