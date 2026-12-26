package com.nocheconfy.kosmia.pc

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.nocheconfy.kosmia.ui.tema.Colores

/** Las fuentes del móvil (app/src/main/res/font), leídas del programa. */
object Letras {
    private fun f(nombre: String, peso: FontWeight) =
        Font(nombre, Letras::class.java.getResourceAsStream("/$nombre.ttf")!!.use { it.readBytes() }, peso, FontStyle.Normal)

    val titulo = FontFamily(f("intertight_800", FontWeight.ExtraBold), f("intertight_700", FontWeight.Bold))
    val cuerpo = FontFamily(f("inter_400", FontWeight.Normal), f("inter_600", FontWeight.SemiBold))
}

private val sinRelleno = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)

/** Los mismos estilos que el móvil (ui/tema/Tema.kt): títulos Inter Tight 800 apretados, texto Inter. */
fun titulo(tam: TextUnit, color: Color = Colores.Tinta, peso: FontWeight = FontWeight.ExtraBold) = TextStyle(
    color = color, fontFamily = Letras.titulo, fontWeight = peso, fontSize = tam,
    letterSpacing = (-0.035).em, lineHeight = tam * 1.02f, lineHeightStyle = sinRelleno,
)

fun texto(tam: TextUnit = 15.sp, color: Color = Colores.Tinta, peso: FontWeight = FontWeight.Normal) = TextStyle(
    color = color, fontFamily = Letras.cuerpo, fontWeight = peso, fontSize = tam, lineHeight = tam * 1.4f,
)

fun fuerte(tam: TextUnit = 15.sp, color: Color = Colores.Tinta) = texto(tam, color, FontWeight.SemiBold)

fun cifras(tam: TextUnit, color: Color = Colores.Tinta) = titulo(tam, color).copy(fontFeatureSettings = "tnum")

/** Un panel de Elysium: sin bordes ni sombras, solo un gris un punto más claro que el fondo. */
fun Modifier.panel(radio: Dp = 24.dp, color: Color = Colores.Panel) = clip(RoundedCornerShape(radio)).background(color)

/** Los iconos que solo hacen falta en el PC (misma rejilla y trazo que ui/tema/Iconos.kt). */
object IconosPc {
    private fun icono(nombre: String, vararg trazos: String, grosor: Float = 1.8f): ImageVector =
        ImageVector.Builder(nombre, 24.dp, 24.dp, 24f, 24f).apply {
            trazos.forEach {
                addPath(
                    pathData = addPathNodes(it), stroke = SolidColor(Color.White), strokeLineWidth = grosor,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    val hoy = icono("hoy", "M4.5 6h15v14h-15zM4.5 10h15M8.5 3.5v4M15.5 3.5v4M8.5 14h2")
    val teclado = icono("teclado", "M3 6.5h18v11H3zM7 10h.01M11 10h.01M15 10h.01M7 14h10")
    val raton = icono("raton", "M12 3a5 5 0 0 1 5 5v8a5 5 0 0 1-10 0V8a5 5 0 0 1 5-5zM12 7v3")
    val ventana = icono("ventana", "M3.5 5h17v14h-17zM3.5 9h17")
    val movil = icono("movil", "M8.5 3h7a1.5 1.5 0 0 1 1.5 1.5v15a1.5 1.5 0 0 1-1.5 1.5h-7A1.5 1.5 0 0 1 7 19.5v-15A1.5 1.5 0 0 1 8.5 3zM11 18h2")
    val tableta = icono("tableta", "M6 3h12a1.5 1.5 0 0 1 1.5 1.5v15A1.5 1.5 0 0 1 18 21H6a1.5 1.5 0 0 1-1.5-1.5v-15A1.5 1.5 0 0 1 6 3zM11 18h2")
    val pc = icono("pc", "M3.5 4.5h17v11h-17zM9 20h6M12 15.5V20")
    val buscar = icono("buscar", "M10.5 4a6.5 6.5 0 1 1 0 13 6.5 6.5 0 0 1 0-13zM15.5 15.5L20 20")
    val mas = icono("mas3", "M5 12h.01M12 12h.01M19 12h.01", grosor = 2.6f)
}
