package com.nocheconfy.kosmia.ui.tema

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.R

object Letras {
    val titulo = FontFamily(Font(R.font.intertight_800, FontWeight.ExtraBold), Font(R.font.intertight_700, FontWeight.Bold))
    val cuerpo = FontFamily(Font(R.font.inter_400, FontWeight.Normal), Font(R.font.inter_600, FontWeight.SemiBold))
}

private val sinRelleno = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)

/** Títulos: Inter Tight 800, apretados (−0,035 em), como en Elysium. */
fun titulo(tam: TextUnit, color: Color = Colores.Tinta, peso: FontWeight = FontWeight.ExtraBold) = TextStyle(
    color = color, fontFamily = Letras.titulo, fontWeight = peso, fontSize = tam,
    letterSpacing = (-0.035).em, lineHeight = tam * 1.02f, lineHeightStyle = sinRelleno,
)

/** Texto normal: Inter. */
fun texto(tam: TextUnit = 15.sp, color: Color = Colores.Tinta, peso: FontWeight = FontWeight.Normal) = TextStyle(
    color = color, fontFamily = Letras.cuerpo, fontWeight = peso, fontSize = tam, lineHeight = tam * 1.4f,
)

fun fuerte(tam: TextUnit = 15.sp, color: Color = Colores.Tinta) = texto(tam, color, FontWeight.SemiBold)

/** Cifras con el ancho fijo (que al contar no bailen). */
fun cifras(tam: TextUnit, color: Color = Colores.Tinta) = titulo(tam, color).copy(fontFeatureSettings = "tnum")

/** Si el sistema pide menos movimiento (animaciones a 0), todo llega a su sitio sin viajar. */
val LocalMenosMovimiento = staticCompositionLocalOf { false }

/** Las animaciones que no acaban nunca (el punto de «Ahora» que late). Las pruebas las apagan para poder esperar a que todo quede quieto. */
val LocalBucles = staticCompositionLocalOf { true }

@Composable
fun TemaKosmia(menosMovimiento: Boolean, sentidos: Sentidos, bucles: Boolean = true, contenido: @Composable () -> Unit) {
    CompositionLocalProvider(
        LocalMenosMovimiento provides menosMovimiento,
        LocalBucles provides (bucles && !menosMovimiento),
        LocalSentidos provides sentidos,
        content = contenido,
    )
}
