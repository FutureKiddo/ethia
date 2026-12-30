package com.nocheconfy.ethia.ui.tema

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Iconos de trazo propios (rejilla de 24, trazo 1,8, puntas redondas). Nada de emojis. */
object Iconos {
    private fun icono(nombre: String, vararg trazos: String, grosor: Float = 1.8f): ImageVector =
        ImageVector.Builder(nombre, 24.dp, 24.dp, 24f, 24f).apply {
            trazos.forEach {
                addPath(
                    pathData = addPathNodes(it),
                    stroke = SolidColor(Color.White),
                    strokeLineWidth = grosor,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
        }.build()

    // ---- la interfaz
    val mas = icono("mas", "M12 5v14M5 12h14")
    val menos = icono("menos", "M5 12h14")
    val hecho = icono("hecho", "M5 12.5l4.5 4.5L19 7.5", grosor = 2.2f)
    val atras = icono("atras", "M15 5l-7 7 7 7")
    val cerrar = icono("cerrar", "M6 6l12 12M18 6L6 18")
    val grafica = icono("grafica", "M5 20V11M12 20V4M19 20v-6")
    val ajustes = icono("ajustes", "M4 7h9M17 7h3M15 5v4M4 17h3M11 17h9M9 15v4")
    val mosaico = icono("mosaico", "M4.5 4.5h6v6h-6zM13.5 4.5h6v6h-6zM4.5 13.5h6v6h-6zM13.5 13.5h6v6h-6z")
    val cartas = icono("cartas", "M7 6.5h10a2 2 0 0 1 2 2V19a2 2 0 0 1-2 2H7a2 2 0 0 1-2-2V8.5a2 2 0 0 1 2-2zM8.5 3.5h7")
    val horario = icono("horario", "M5 5h.01M5 12h.01M5 19h.01M9.5 5H20M9.5 12h7M9.5 19H19", grosor = 2.2f)
    val estrella = icono("estrella", "M12 3.5l2.6 5.3 5.9.9-4.3 4.1 1 5.8L12 16.9l-5.2 2.7 1-5.8L3.5 9.7l5.9-.9z")
    val reloj = icono("reloj", "M12 3a9 9 0 1 1 0 18 9 9 0 0 1 0-18zM12 7.5V12l3 2")
    val papelera = icono("papelera", "M4 7h16M10 11v6M14 11v6M6 7l1 13h10l1-13M9 7V4h6v3")
    val archivar = icono("archivar", "M3.5 4.5h17v4h-17zM5 8.5V20h14V8.5M10 12h4")
    val copiar = icono("copiar", "M9 9h11v11H9zM5 15H4V4h11v1")
    val casa = icono("casa", "M4 11l8-7 8 7v9H4zM10 20v-6h4v6")
    val campana = icono("campana", "M6 16v-5a6 6 0 0 1 12 0v5l2 2H4zM10 20.5a2 2 0 0 0 4 0")
    val sonido = icono("sonido", "M4 9h4l5-4v14l-5-4H4zM16 9a4 4 0 0 1 0 6M18.5 6.5a7.5 7.5 0 0 1 0 11")
    val vibrar = icono("vibrar", "M9 4h6a1 1 0 0 1 1 1v14a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V5a1 1 0 0 1 1-1zM4.5 9v6M19.5 9v6M2 11v2M22 11v2")
    val deshacer = icono("deshacer", "M9 14L4 9l5-5M4 9h10a6 6 0 0 1 0 12h-3")
    val sincro = icono("sincro", "M20 12a8 8 0 0 1-14 5.3M4 12a8 8 0 0 1 14-5.3M18.5 3v4h-4M5.5 21v-4h4")
    val traer = icono("traer", "M12 4v11M7 10l5 5 5-5M5 20h14")
    val llevar = icono("llevar", "M12 15V4M7 9l5-5 5 5M5 20h14")
    val lapiz = icono("lapiz", "M4 20h4L19 9l-4-4L4 16zM13.5 6.5l4 4")
    val nota = icono("nota", "M5 4h14v11l-5 5H5zM14 20v-5h5")
    val izquierda = icono("izquierda", "M14.5 6l-6 6 6 6")
    val derecha = icono("derecha", "M9.5 6l6 6-6 6")
    val luego = icono("luego", "M12 3a9 9 0 1 1-9 9M12 7.5V12l3 2M3 4v4.5h4.5")
    val meandro = icono("meandro", "M3.5 20.5V3.5h17v13h-13v-9h9v5h-5", grosor = 2f)

    /** El brote de Ethia (de éthos, «costumbre»): un tallo con dos hojas, como el icono de la app. */
    val brote = icono("brote", "M11.7 20.5V10.2M11.7 10.2C12.2 6.6 14.9 4.6 18.5 4.3C18.3 7.9 15.6 10.1 11.7 10.2zM11.7 14.1C11.3 10.9 9.1 9.3 5.6 9.3C5.8 12.3 8 14.1 11.7 14.1z", grosor = 2f)

    // ---- los hábitos (las mismas claves que Glaux)
    private val habitos = mapOf(
        "gimnasio" to icono("gimnasio", "M6 7v10M18 7v10M3 10v4M21 10v4M6 12h12", grosor = 2f),
        "agua" to icono("agua", "M12 3s6 6.5 6 11a6 6 0 0 1-12 0c0-4.5 6-11 6-11z"),
        "medicina" to icono("medicina", "M8.5 8a3.5 3.5 0 0 1 7 0v8a3.5 3.5 0 0 1-7 0zM8.5 12h7"),
        "fruta" to icono("fruta", "M12 7.5c-1.4-1.1-3.4-1.4-4.8-.4-2.2 1.5-2.5 5-1.4 8 1.1 3.2 3.1 5.4 4.7 5.4.7 0 1-.4 1.5-.4s.8.4 1.5.4c1.6 0 3.6-2.2 4.7-5.4 1.1-3 .8-6.5-1.4-8-1.4-1-3.4-.7-4.8.4zM12 7.5c0-2 1-3.5 3-4.5"),
        "comer" to icono("comer", "M7 3v18M4.5 3v5a2.5 2.5 0 0 0 5 0V3M17.5 21V3c-2.2 1.3-3.5 4-3.5 7.5h3.5"),
        "idiomas" to icono("idiomas", "M4 5h16v11H10l-5 4v-4H4zM9 13.5l3-6.5 3 6.5M10.2 11h3.6"),
        "estudiar" to icono("estudiar", "M2.5 9l9.5-5 9.5 5-9.5 5zM6.5 11v5c3 2.5 8 2.5 11 0v-5M21.5 9v6"),
        "leer" to icono("leer", "M4 5h6a2 2 0 0 1 2 2v13a2 2 0 0 0-2-2H4zM20 5h-6a2 2 0 0 0-2 2v13a2 2 0 0 1 2-2h6z"),
        "meditar" to icono("meditar", "M12 4a2 2 0 1 1 0 4 2 2 0 0 1 0-4zM6 13.5l3-3h6l3 3M9 10.5V15l-4.5 4h15L15 15v-4.5"),
        "dormir" to icono("dormir", "M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5z"),
        "desconectar" to icono("desconectar", "M8.5 3h7a1.5 1.5 0 0 1 1.5 1.5v15a1.5 1.5 0 0 1-1.5 1.5h-7A1.5 1.5 0 0 1 7 19.5v-15A1.5 1.5 0 0 1 8.5 3zM4 4l16 16"),
        "musica" to icono("musica", "M9 18V5l11-2v13M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM20 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z"),
        "ordenar" to icono("ordenar", "M14.5 3l-3.5 8.5M5.5 12h11l1.5 8.5H4zM8.5 16v4.5M12 16v4.5"),
        "pasear" to icono("pasear", "M13 3a1.6 1.6 0 1 1 0 3.2A1.6 1.6 0 0 1 13 3zM12 8.5l-1 5-2.2 7M11 13.5l3 2.5 1 4.5M8 11.5l4-3 4 3"),
        "deporte" to icono("deporte", "M12 3a9 9 0 1 1 0 18 9 9 0 0 1 0-18zM3.5 9.5c3 1.5 6 1.5 8.5 0s5.5-1.5 8.5 0M3.5 14.5c3-1.5 6-1.5 8.5 0s5.5 1.5 8.5 0"),
        "diario" to icono("diario", "M6 3h11a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6zM9 3v18M12 8h4M12 12h4"),
    )

    fun deHabito(clave: String): ImageVector = habitos[clave] ?: habitos.getValue("diario")
    val claves get() = habitos.keys.toList()
}

@Composable
fun Icono(v: ImageVector, color: Color, modifier: Modifier = Modifier, tam: Dp = 22.dp, descripcion: String? = null) {
    Image(rememberVectorPainter(v), descripcion, modifier.size(tam), colorFilter = ColorFilter.tint(color))
}
