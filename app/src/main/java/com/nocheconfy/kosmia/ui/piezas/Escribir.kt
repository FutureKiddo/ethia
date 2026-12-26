package com.nocheconfy.kosmia.ui.piezas

import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.logica.TextoNatural
import com.nocheconfy.kosmia.ui.tema.Colores
import com.nocheconfy.kosmia.ui.tema.Haptica
import com.nocheconfy.kosmia.ui.tema.Icono
import com.nocheconfy.kosmia.ui.tema.Iconos
import com.nocheconfy.kosmia.ui.tema.LocalMenosMovimiento
import com.nocheconfy.kosmia.ui.tema.Muelles
import com.nocheconfy.kosmia.ui.tema.pulsable
import com.nocheconfy.kosmia.ui.tema.texto
import java.time.LocalDate
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Una pieza que aparece con un pequeño salto (de 70 % a su tamaño, con rebote). */
fun Modifier.aparecer(): Modifier = composed {
    val menos = LocalMenosMovimiento.current
    val e = remember { Animatable(if (menos) 1f else 0.7f) }
    val a = remember { Animatable(if (menos) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (menos) return@LaunchedEffect
        coroutineScope {
            launch { a.animateTo(1f, Muelles.efecto()) }
            e.animateTo(1f, Muelles.rebote())
        }
    }
    graphicsLayer { scaleX = e.value; scaleY = e.value; alpha = a.value }
}

/**
 * El campo para escribir un hábito como lo dirías («leer 20 min a las 22h»). Debajo, en directo,
 * las piezas que Kosmia ha entendido; cada una aparece con un saltito.
 */
@Composable
fun Escribir(
    texto: String,
    alCambiar: (String) -> Unit,
    hoy: LocalDate,
    alCrear: () -> Unit,
    modifier: Modifier = Modifier,
    pista: String = "leer 20 min a las 22h",
    foco: FocusRequester? = null,
) {
    val vacio = texto.isBlank()
    val boton by animateColorAsState(if (vacio) Colores.Panel3 else Colores.Egeo, Muelles.efecto(), label = "boton")
    val mas by animateColorAsState(if (vacio) Colores.Gris2 else Colores.SobreEgeo, Muelles.efecto(), label = "mas")
    Row(
        modifier.fillMaxWidth().height(60.dp).clip(CircleShape).background(Colores.Panel).padding(start = 22.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) {
            if (texto.isEmpty()) BasicText(pista, style = texto(16.sp, Colores.Gris2))
            BasicTextField(
                value = texto,
                onValueChange = { alCambiar(it.take(120)) },
                modifier = Modifier.fillMaxWidth().let { if (foco != null) it.focusRequester(foco) else it }.semantics { contentDescription = "Escribe un hábito" },
                textStyle = texto(16.sp),
                singleLine = true,
                cursorBrush = SolidColor(Colores.Egeo),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (!vacio) alCrear() }),
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(44.dp)
                .pulsable(null, if (vacio) Haptica.Rechazar else null, escala = 0.88f, habilitado = true, etiqueta = "Crear hábito") {
                    if (!vacio) alCrear()
                }
                .clip(CircleShape)
                .background(boton),
            contentAlignment = Alignment.Center,
        ) { Icono(Iconos.mas, mas, tam = 22.dp) }
    }
}

/** Las piezas entendidas, en fila; cuando cambian, las nuevas entran con un salto y las demás se recolocan. */
@Composable
fun PiezasEntendidas(texto: String, hoy: LocalDate, modifier: Modifier = Modifier) {
    val piezas = remember(texto, hoy) {
        if (texto.isBlank()) emptyList()
        else TextoNatural.leer(texto, hoy, id = "vista").let { listOf(it.habito.nombre) + it.piezas }.distinct()
    }
    LazyRow(
        modifier.fillMaxWidth().height(if (piezas.isEmpty()) 0.dp else 46.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(top = 10.dp),
    ) {
        itemsIndexed(piezas, key = { _, p -> p }) { i, p ->
            Etiqueta(
                p,
                Modifier.animateItem(fadeInSpec = null, placementSpec = Muelles.espacial(IntOffset.VisibilityThreshold), fadeOutSpec = Muelles.efectoRapido()).aparecer(),
                fondo = if (i == 0) Colores.EgeoHondo else Colores.Panel2,
                tinta = if (i == 0) Colores.Egeo else Colores.Tinta,
            )
        }
    }
}

