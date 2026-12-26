package com.nocheconfy.kosmia.ui.piezas

import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Curvas
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.LocalSentidos
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.Sonido
import com.nocheconfy.kosmia.ui.tema.fuerte
import com.nocheconfy.kosmia.ui.tema.pulsable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Hoja que sube desde abajo con un muelle. Se cierra tocando fuera, con «atrás» o arrastrándola hacia
 * abajo (si la sueltas antes de la mitad, vuelve a su sitio con un rebote).
 */
@Composable
fun BoxScope.Hoja(visible: Boolean, alCerrar: () -> Unit, contenido: @Composable ColumnScope.() -> Unit) {
    val sentidos = LocalSentidos.current
    val vista = LocalView.current
    val scope = rememberCoroutineScope()
    val arrastre = remember { Animatable(0f) }
    val cierre = with(LocalDensity.current) { 140.dp.toPx() }
    var estaba by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible) arrastre.snapTo(0f)
        if (visible != estaba) {
            sentidos.oir(if (visible) Sonido.Abrir else Sonido.Cerrar)
            estaba = visible
        }
    }
    AnimatedVisibility(visible, Modifier.matchParentSize(), enter = fadeIn(Muelles.efectoLento()), exit = fadeOut(tween(200))) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(remember { MutableInteractionSource() }, null, onClickLabel = "Cerrar") { alCerrar() }
        )
    }
    AnimatedVisibility(
        visible,
        Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically(androidx.compose.animation.core.spring(0.82f, 340f, IntOffset.VisibilityThreshold)) { it },
        exit = slideOutVertically(tween(240, easing = Curvas.irse)) { it },
    ) {
        Column(
            Modifier
                .widthIn(max = com.nocheconfy.kosmia.ui.ANCHO_MAXIMO)
                .fillMaxWidth()
                .graphicsLayer { translationY = arrastre.value }
                .clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp))
                .background(Colores.Panel)
                .clickable(remember { MutableInteractionSource() }, null) { }
                .draggable(
                    rememberDraggableState { d -> scope.launch { arrastre.snapTo((arrastre.value + d).coerceAtLeast(-24f)) } },
                    Orientation.Vertical,
                    onDragStopped = { v ->
                        if (arrastre.value > cierre || v > 1800f) { sentidos.sentir(Haptica.Toque, vista); alCerrar() }
                        else arrastre.animateTo(0f, Muelles.espacialRapido())
                    },
                )
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
        ) {
            Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(40.dp, 5.dp).clip(CircleShape).background(Colores.Apagado))
            }
            contenido()
        }
    }
}

/** Un aviso abajo («Borrado. Deshacer»). Se va solo a los 4 segundos. */
data class Aviso(val texto: String, val accion: String? = null, val alAccion: (() -> Unit)? = null, val id: Long = System.nanoTime())

@Composable
fun BoxScope.AvisoAbajo(aviso: Aviso?, alQuitar: () -> Unit) {
    LaunchedEffect(aviso?.id) {
        if (aviso != null) { delay(4000); alQuitar() }
    }
    var ultimo by remember { mutableStateOf(aviso) }
    if (aviso != null) ultimo = aviso
    AnimatedVisibility(
        aviso != null,
        Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(16.dp),
        enter = slideInVertically(Muelles.espacial(IntOffset.VisibilityThreshold)) { it } + scaleIn(Muelles.espacial(), initialScale = 0.86f) + fadeIn(Muelles.efecto()),
        exit = slideOutVertically(tween(200, easing = Curvas.irse)) { it / 2 } + fadeOut(tween(160)) + scaleOut(tween(200), targetScale = 0.94f),
    ) {
        val a = ultimo ?: return@AnimatedVisibility
        Row(
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clip(CircleShape)
                .background(Colores.Panel3)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(start = 22.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(a.texto, Modifier.weight(1f).padding(vertical = 10.dp), style = fuerte(15.sp), maxLines = 2)
            if (a.accion != null && a.alAccion != null) {
                Spacer(Modifier.width(8.dp))
                BasicText(
                    a.accion,
                    Modifier
                        .clip(CircleShape)
                        .pulsable(Sonido.Desmarcar, Haptica.Toque) { a.alAccion.invoke(); alQuitar() }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    style = fuerte(15.sp, Colores.Egeo),
                )
            } else Spacer(Modifier.height(40.dp))
        }
    }
}
