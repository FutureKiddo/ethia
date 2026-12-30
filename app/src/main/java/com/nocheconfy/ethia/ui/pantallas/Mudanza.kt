package com.nocheconfy.ethia.ui.pantallas

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocheconfy.ethia.mudanza.Mudanza
import com.nocheconfy.ethia.ui.piezas.Etiqueta
import com.nocheconfy.ethia.ui.piezas.Pildora
import com.nocheconfy.ethia.ui.piezas.PildoraOscura
import com.nocheconfy.ethia.ui.piezas.panel
import com.nocheconfy.ethia.ui.tema.Colores
import com.nocheconfy.ethia.ui.tema.Icono
import com.nocheconfy.ethia.ui.tema.Iconos
import com.nocheconfy.ethia.ui.tema.LocalBucles
import com.nocheconfy.ethia.ui.tema.LocalMenosMovimiento
import com.nocheconfy.ethia.ui.tema.fuerte
import com.nocheconfy.ethia.ui.tema.texto
import com.nocheconfy.ethia.ui.tema.titulo

/** Por dónde va la mudanza de Kosmia a Ethia (lo que enseña [PantallaMudanza]). */
sealed interface FaseMudanza {
    /** Trayendo tus datos de Kosmia (unos segundos). */
    data object Trayendo : FaseMudanza

    /** Ya está: lo que llegó, los permisos que hay que volver a dar y si queda la Kosmia de antes. */
    data class Hecha(val r: Mudanza.Resultado, val antes: Mudanza.Permisos, val ahora: Mudanza.Permisos, val viejaInstalada: Boolean) : FaseMudanza

    /** No salió: Ethia y Kosmia siguen como estaban. */
    data class Fallo(val motivo: String) : FaseMudanza

    /** Kosmia 0.3.1 o antes: todavía no sabe dar sus datos; hay que actualizarla (Elysium lo hace). */
    data object FaltaPuente : FaseMudanza
}

/**
 * Lo primero que se ve en Ethia si tenías Kosmia: «Kosmia ahora es Ethia», mientras se trae tus hábitos, tu
 * historial y tus ajustes, y luego «Ya está», con los permisos que Android vuelve a pedir y el botón para quitar
 * la de antes.
 */
@Composable
fun PantallaMudanza(
    fase: FaseMudanza,
    alPermitirAvisos: () -> Unit,
    alAbrirAlarmas: () -> Unit,
    alQuitarVieja: () -> Unit,
    alEmpezar: () -> Unit,
    alProbarOtraVez: () -> Unit,
    alEmpezarSinNada: () -> Unit,
) {
    Hueco {
        when (fase) {
            FaseMudanza.Trayendo -> {
                Cabeza("Kosmia ahora es Ethia", "Nos traemos tus hábitos, tu historial y tus ajustes. Son unos segundos: no cierres la app.")
                Spacer(Modifier.height(36.dp))
                Girando()
            }
            is FaseMudanza.Hecha -> {
                val r = fase.r
                val habitos = if (r.habitos == 1) "1 hábito" else "${r.habitos} hábitos"
                val dias = if (r.dias == 1) "1 día" else "${r.dias} días"
                Cabeza("Ya está", "$habitos y $dias de historial ya están en Ethia, con tus ajustes y tu casa.")
                val pedirAvisos = fase.antes.avisos && !fase.ahora.avisos
                val pedirExactas = fase.antes.exactas && !fase.ahora.exactas
                if (pedirAvisos || pedirExactas) {
                    Spacer(Modifier.height(28.dp))
                    BasicText("Ethia es una app nueva para Android: vuelve a darle permiso.", style = texto(15.sp, Colores.Gris))
                    Spacer(Modifier.height(14.dp))
                    if (fase.antes.avisos) {
                        Permiso(Iconos.campana, "Avisos", "Te recuerda cada hábito a su hora.", fase.ahora.avisos, "Permitir", alPermitirAvisos)
                        Spacer(Modifier.height(10.dp))
                    }
                    if (fase.antes.exactas) {
                        Permiso(Iconos.reloj, "A su hora exacta", "Sin esto, los avisos salen con unos minutos de margen.", fase.ahora.exactas, "Abrir ajustes", alAbrirAlarmas)
                    }
                }
                Spacer(Modifier.height(32.dp))
                Pildora("Empezar", Modifier.fillMaxWidth(), alPulsar = alEmpezar)
                if (fase.viejaInstalada) {
                    Spacer(Modifier.height(10.dp))
                    PildoraOscura("Quitar Kosmia de antes", Modifier.fillMaxWidth(), alPulsar = alQuitarVieja)
                }
            }
            is FaseMudanza.Fallo -> {
                Cabeza("No ha salido", fase.motivo)
                Spacer(Modifier.height(32.dp))
                Pildora("Probar otra vez", Modifier.fillMaxWidth(), alPulsar = alProbarOtraVez)
                Spacer(Modifier.height(10.dp))
                PildoraOscura("Empezar sin traer nada", Modifier.fillMaxWidth(), alPulsar = alEmpezarSinNada)
            }
            FaseMudanza.FaltaPuente -> {
                Cabeza(
                    "Kosmia ahora es Ethia",
                    "Tienes Kosmia, pero una versión que aún no sabe pasar tus hábitos a Ethia. Actualízala desde Elysium (lo hace solo) y vuelve a abrir Ethia.",
                )
                Spacer(Modifier.height(32.dp))
                Pildora("Volver a mirar", Modifier.fillMaxWidth(), alPulsar = alProbarOtraVez)
                Spacer(Modifier.height(10.dp))
                PildoraOscura("Empezar sin traer nada", Modifier.fillMaxWidth(), alPulsar = alEmpezarSinNada)
            }
        }
    }
}

/**
 * El puente (la Kosmia de antes) después de la mudanza: ya no hace nada, solo te lleva a Ethia o se quita.
 */
@Composable
fun PantallaYaUsas(ethiaInstalada: Boolean, alAbrirEthia: () -> Unit, alQuitar: () -> Unit) {
    Hueco {
        Cabeza(
            "Ya usas Ethia",
            "Tus hábitos, tu historial y tus ajustes ya están en Ethia. Esta app ya no hace nada: puedes quitarla.",
        )
        Spacer(Modifier.height(32.dp))
        if (ethiaInstalada) {
            Pildora("Abrir Ethia", Modifier.fillMaxWidth(), alPulsar = alAbrirEthia)
            Spacer(Modifier.height(10.dp))
            PildoraOscura("Quitar esta app", Modifier.fillMaxWidth(), alPulsar = alQuitar)
        } else {
            Pildora("Quitar esta app", Modifier.fillMaxWidth(), alPulsar = alQuitar)
        }
    }
}

@Composable
private fun Hueco(contenido: @Composable ColumnScope.() -> Unit) {
    Box(
        Modifier.fillMaxSize().background(Colores.Fondo).windowInsetsPadding(WindowInsets.systemBars),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp),
            content = contenido,
        )
    }
}

@Composable
private fun Cabeza(titular: String, explicacion: String) {
    Icono(Iconos.brote, Colores.Egeo, tam = 48.dp)
    Spacer(Modifier.height(22.dp))
    BasicText(titular, style = titulo(36.sp))
    Spacer(Modifier.height(12.dp))
    BasicText(explicacion, style = texto(17.sp, Colores.Tinta2))
}

@Composable
private fun Permiso(icono: ImageVector, nombre: String, para: String, dado: Boolean, boton: String, alPulsar: () -> Unit) {
    Row(Modifier.fillMaxWidth().panel().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icono(icono, if (dado) Colores.Egeo else Colores.Gris, tam = 22.dp)
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            BasicText(nombre, style = fuerte(16.sp))
            BasicText(para, style = texto(13.sp, Colores.Gris))
        }
        if (dado) Etiqueta("Listo", fondo = Colores.EgeoHondo, tinta = Colores.Egeo)
        else Pildora(boton, alto = 40.dp, relleno = 16.dp, alPulsar = alPulsar)
    }
}

/** Un arco que gira mientras llegan tus datos (quieto si el sistema pide menos movimiento, y en las pruebas). */
@Composable
private fun Girando() {
    if (LocalMenosMovimiento.current || !LocalBucles.current) Arco(-90f)
    else {
        val giro by rememberInfiniteTransition(label = "giro").animateFloat(
            0f, 360f, infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart), label = "angulo",
        )
        Arco(giro - 90f)
    }
}

@Composable
private fun Arco(desde: Float) {
    Canvas(Modifier.size(44.dp)) {
        val grosor = 4.dp.toPx()
        drawArc(Colores.Panel3, 0f, 360f, false, style = Stroke(grosor))
        drawArc(Colores.Egeo, desde, 100f, false, style = Stroke(grosor, cap = StrokeCap.Round))
    }
}
