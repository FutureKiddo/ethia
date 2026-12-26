package com.nocheconfy.kosmia.ui.tema

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Los muelles de Material 3 Expressive (MotionScheme.expressive): los «espaciales» mueven cosas de sitio
 * y rebotan un poco; los de «efecto» cambian color u opacidad y no rebotan nunca.
 */
object Muelles {
    fun <T> espacialRapido(umbral: T? = null) = spring(0.6f, 800f, umbral)
    fun <T> espacial(umbral: T? = null) = spring(0.8f, 380f, umbral)
    fun <T> espacialLento(umbral: T? = null) = spring(0.8f, 200f, umbral)
    fun <T> efectoRapido(umbral: T? = null) = spring(1f, 3800f, umbral)
    fun <T> efecto(umbral: T? = null) = spring(1f, 1600f, umbral)
    fun <T> efectoLento(umbral: T? = null) = spring(1f, 800f, umbral)

    /** Para mover pantallas enteras (desplazamientos en píxeles enteros). */
    val pantalla: FiniteAnimationSpec<IntOffset> = spring(0.86f, 320f, IntOffset.VisibilityThreshold)

    /** Un rebote con ganas (el aro que se cierra, el sello de «hecho»). */
    fun <T> rebote(umbral: T? = null) = spring(0.45f, Spring.StiffnessMediumLow, umbral)
}

/** Curvas «enfatizadas» de Material 3 para lo que no es muelle (dibujar un trazo, un barrido). */
object Curvas {
    val llegar = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    val irse = CubicBezierEasing(0.3f, 0f, 0.8f, 0.15f)
    val normal = CubicBezierEasing(0.2f, 0f, 0f, 1f)
}

/** Si el sistema tiene las animaciones quitadas (Opciones de desarrollador o Accesibilidad). */
fun menosMovimiento(ctx: Context): Boolean =
    Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/**
 * Un toque con cuerpo: al apretar encoge (rápido, sin rebote) y al soltar vuelve con un rebote suave;
 * además suena y vibra. Sin la onda gris de Android: el propio botón es la respuesta.
 */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.pulsable(
    sonido: Sonido? = Sonido.Toque,
    haptica: Haptica? = Haptica.Toque,
    escala: Float = 0.96f,
    habilitado: Boolean = true,
    etiqueta: String? = null,
    rol: Role = Role.Button,
    alPulsarLargo: (() -> Unit)? = null,
    alPulsar: () -> Unit,
): Modifier = composed {
    val fuente = remember { MutableInteractionSource() }
    val apretado by fuente.collectIsPressedAsState()
    val menos = LocalMenosMovimiento.current
    val sentidos = LocalSentidos.current
    val vista = LocalView.current
    val e by animateFloatAsState(
        targetValue = if (apretado && !menos) escala else 1f,
        animationSpec = if (apretado) Muelles.efectoRapido() else spring(0.5f, 700f),
        label = "pulsar",
    )
    graphicsLayer { scaleX = e; scaleY = e }.combinedClickable(
        interactionSource = fuente,
        indication = null,
        enabled = habilitado,
        role = rol,
        onClickLabel = etiqueta,
        onLongClick = alPulsarLargo?.let { f -> { sentidos.sentir(Haptica.Largo, vista); f() } },
    ) {
        sonido?.let(sentidos::oir)
        haptica?.let { sentidos.sentir(it, vista) }
        alPulsar()
    }
}

/**
 * La entrada de cada pieza de una pantalla: sube 24 dp y aparece, una detrás de otra (45 ms entre piezas).
 * Con «menos movimiento» ya está en su sitio desde el principio.
 */
fun Modifier.entrada(indice: Int, activa: Boolean = true, retardo: Int = 45, distancia: Dp = 24.dp): Modifier = composed {
    val menos = LocalMenosMovimiento.current
    // «activa» se apaga al poco de abrir la pantalla: lo que entra luego al hacer scroll ya está en su sitio
    val p = remember { Animatable(if (menos || !activa) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!menos && p.value < 1f) {
            delay(indice.coerceAtMost(14) * retardo.toLong())
            p.animateTo(1f, spring(0.8f, 260f))
        }
    }
    val d = with(LocalDensity.current) { distancia.toPx() }
    graphicsLayer {
        alpha = p.value.coerceIn(0f, 1f)
        translationY = (1f - p.value) * d
    }
}

/**
 * Un número que, al cambiar, hace rodar solo las cifras que cambian (hacia arriba si sube, hacia abajo si baja),
 * como un cuentakilómetros. Las cifras llevan ancho fijo para que nada baile.
 */
@Composable
fun Cifra(texto: String, estilo: TextStyle, modifier: Modifier = Modifier, sube: Boolean = true) {
    val menos = LocalMenosMovimiento.current
    Row(modifier) {
        // Se alinean por la derecha: la cifra de las unidades siempre es la misma «columna».
        val ancho = texto.length
        texto.forEachIndexed { i, c ->
            val columna = ancho - i
            androidx.compose.runtime.key(columna) {
                AnimatedContent(
                    targetState = c,
                    transitionSpec = {
                        if (menos) {
                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                        } else {
                            val dir = if (sube) 1 else -1
                            (slideInVertically(Muelles.espacial(IntOffset.VisibilityThreshold)) { it * dir } + fadeIn(Muelles.efecto()))
                                .togetherWith(slideOutVertically(Muelles.espacial(IntOffset.VisibilityThreshold)) { -it * dir } + fadeOut(Muelles.efectoRapido()))
                                .using(SizeTransform(clip = true))
                        }
                    },
                    label = "cifra",
                ) { letra -> BasicText(letra.toString(), style = estilo) }
            }
        }
    }
}

/**
 * Un contador que, al aparecer, sube desde 0 hasta su valor (las estadísticas «llegan»), y después
 * acompaña cada cambio. Formato libre: «84 %», «19/26»…
 */
@Composable
fun Contador(valor: Int, estilo: TextStyle, modifier: Modifier = Modifier, duracion: Int = 900, formato: (Int) -> String = { it.toString() }) {
    val menos = LocalMenosMovimiento.current
    val a = remember { Animatable(if (menos) valor.toFloat() else 0f) }
    LaunchedEffect(valor) {
        if (menos) { a.snapTo(valor.toFloat()); return@LaunchedEffect }
        a.animateTo(valor.toFloat(), tween(duracion, easing = Curvas.llegar))
    }
    BasicText(formato(Math.round(a.value)), modifier, style = estilo)
}
